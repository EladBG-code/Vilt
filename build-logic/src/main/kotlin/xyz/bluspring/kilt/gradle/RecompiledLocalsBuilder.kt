// Written for Vilt, 25 December 2026.
package xyz.bluspring.kilt.gradle

import org.gradle.api.Project
import org.objectweb.asm.ClassReader
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.LocalVariableNode
import org.objectweb.asm.tree.MethodNode
import java.io.File
import java.lang.reflect.Modifier
import java.util.jar.JarFile

/**
 * Writes `recompiled_locals.txt` for `RecompiledLocals`: the Minecraft classes that NeoForge patches and ships as
 * javac compiled them again, and in each method the types whose locals stand in another order after the patch. A type
 * with a minus before it has no locals there any more.
 */
object RecompiledLocalsBuilder {
    /**
     * @param mojangJar Minecraft with Mojang's names and Mojang's bytecode
     * @param patchedJar the classes that NeoForge puts in place of those
     */
    fun write(project: Project, mojangJar: File, patchedJar: File) {
        val lines = StringBuilder()

        JarFile(mojangJar).use { mojang ->
            JarFile(patchedJar).use { patched ->
                for (entry in patched.entries().asSequence().sortedBy { it.name }) {
                    // Some classes exist only in the patch, so Minecraft doesn't have them at all here.
                    if (!entry.name.endsWith(".class") || mojang.getEntry(entry.name) == null)
                        continue

                    val patchedClass = readClass(patched, entry.name)
                    val patchedMethods = patchedClass.methods.associateBy { it.name + it.desc }
                    lines.append("c\t${patchedClass.name}\n")

                    val mojangClass = readClass(mojang, entry.name)
                    for (method in mojangClass.methods) {
                        val patchedMethod = lambdaAround(method, mojangClass, patchedClass) ?: patchedMethods[method.name + method.desc] ?: continue
                        val types = reorderedTypes(method, patchedMethod)
                            .map { type -> if (locals(patchedMethod).none { it.desc == type }) "-$type" else type }

                        if (types.isNotEmpty())
                            lines.append("\tm\t${method.name}\t${method.desc}\t${types.joinToString("\t")}\n")
                    }
                }
            }
        }

        project.file("src/main/resources/recompiled_locals.txt").writeText(lines.toString())
    }

    /**
     * The lambda in which NeoForge put the whole code of a method, so that it can run it later. A mixin for that code names the lambda. Vilt
     * leads it to the method, and there it looks for the locals that the lambda has.
     */
    private fun lambdaAround(method: MethodNode, mojangClass: ClassNode, patchedClass: ClassNode): MethodNode? {
        fun isLambda(other: MethodNode) = other.name.startsWith("lambda\$" + method.name + "\$") && other.desc == method.desc

        return if (mojangClass.methods.any(::isLambda)) null else patchedClass.methods.singleOrNull(::isLambda)
    }

    /** The types whose locals stand in another order after the patch. */
    fun reorderedTypes(method: MethodNode, patchedMethod: MethodNode): List<String> {
        return (locals(method) + locals(patchedMethod)).map { it.desc }.toSortedSet()
            .filter { slotOrder(method, it) != slotOrder(patchedMethod, it) }
    }

    private fun readClass(jar: JarFile, name: String): ClassNode {
        val classNode = ClassNode(Opcodes.ASM9)
        jar.getInputStream(jar.getEntry(name)).use { ClassReader(it).accept(classNode, ClassReader.SKIP_FRAMES) }
        return classNode
    }

    /** The locals of a method without `this` and the arguments. */
    private fun locals(method: MethodNode): List<LocalVariableNode> {
        val firstSlot = Type.getArgumentTypes(method.desc).sumOf { it.size } + if (Modifier.isStatic(method.access)) 0 else 1
        return method.localVariables.orEmpty().filter { it.index >= firstSlot }
    }

    /**
     * The slots of a type's locals in the order in which they come into use, counted within the type: 0, 2, 1 when the
     * last one to come takes a slot between the others. Mixins count the locals of a type by slot, so when a patch
     * leaves this order as it was, a mixin written for NeoForge counts to the same local in Mojang's class.
     */
    private fun slotOrder(method: MethodNode, type: String): List<Int> {
        val slots = locals(method).filter { it.desc == type }
            .sortedWith(compareBy({ method.instructions.indexOf(it.start) }, { it.index }))
            .map { it.index }
            .distinct()

        return slots.map { slot -> slots.count { it < slot } }
    }
}
