// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.gradle

import org.gradle.api.Project
import org.objectweb.asm.ClassReader
import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.AbstractInsnNode
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.FieldInsnNode
import org.objectweb.asm.tree.IntInsnNode
import org.objectweb.asm.tree.LdcInsnNode
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.MethodNode
import org.objectweb.asm.tree.TypeInsnNode
import java.io.File
import java.util.jar.JarFile
import kotlin.math.max

/**
 * Writes `recompiled_lambdas.txt` for `RecompiledLambdas`: which lambda of Minecraft each lambda is that has another name or other parameters in the
 * classes NeoForge compiles again. Javac counts the lambdas of a class, so each one that NeoForge adds or takes away moves the numbers after it.
 */
object RecompiledLambdasBuilder {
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
                    val originals = lambdas(readClass(mojang, entry.name))
                    val classLines = lambdas(patchedClass)
                        .flatMap { (method, lambdas) -> match(lambdas, originals[method].orEmpty()) }
                        .filter { (lambda, original) -> original == null || lambda.name != original.name || lambda.desc != original.desc }
                        .joinToString("") { (lambda, original) ->
                            "\t${lambda.name}\t${lambda.desc}${if (original == null) "" else "\t${original.name}\t${original.desc}"}\n"
                        }

                    if (classLines.isNotEmpty())
                        lines.append("c\t${patchedClass.name}\n").append(classLines)
                }
            }
        }

        project.file("src/main/resources/recompiled_lambdas.txt").writeText(lines.toString())
    }

    /** The lambdas of a class in the order of their numbers, by the part of the name before it, which tells the method they stand in. */
    private fun lambdas(classNode: ClassNode): Map<String, List<MethodNode>> {
        return classNode.methods.filter { it.name.startsWith("lambda$") }
            .sortedBy { it.name.substringAfterLast('$').toInt() }
            .groupByTo(sortedMapOf()) { it.name.substringBeforeLast('$') }
    }

    /**
     * Finds the original of each of a method's lambdas. The order stays the same in both, so of all ways to pair them in that order it is the one in
     * which the pairs are the most alike.
     */
    private fun match(lambdas: List<MethodNode>, originals: List<MethodNode>): List<Pair<MethodNode, MethodNode?>> {
        val likeness = lambdas.map { lambda -> originals.map { likeness(lambda, it) } }
        val best = Array(lambdas.size + 1) { DoubleArray(originals.size + 1) }

        for (i in lambdas.indices.reversed()) {
            for (j in originals.indices.reversed())
                best[i][j] = maxOf(best[i + 1][j], best[i][j + 1], likeness[i][j] + best[i + 1][j + 1])
        }

        val pairs = mutableListOf<Pair<MethodNode, MethodNode?>>()
        var j = 0

        for ((i, lambda) in lambdas.withIndex()) {
            val partner = (j..<originals.size).firstOrNull { likeness[i][it] > 0 && best[i][j] == likeness[i][it] + best[i + 1][it + 1] }
            pairs.add(lambda to partner?.let(originals::get))
            if (partner != null)
                j = partner + 1
        }

        return pairs
    }

    /** How much of two lambdas is the same, and 0 for two that have nothing to do with each other. The same parameters count too. */
    private fun likeness(lambda: MethodNode, original: MethodNode): Double {
        val first = lambda.instructions.mapNotNull(::describe)
        val second = original.instructions.mapNotNull(::describe)
        var row = IntArray(second.size + 1)

        // The length of the longest run of instructions that both have in the same order.
        for (instruction in first) {
            val next = IntArray(second.size + 1)
            for (j in second.indices)
                next[j + 1] = if (instruction == second[j]) row[j] + 1 else max(row[j + 1], next[j])
            row = next
        }

        val same = 2.0 * row.last() / (first.size + second.size)
        return if (lambda.desc == original.desc) same + 0.3 else if (same > 0.4) same * 0.8 else 0.0
    }

    /** What an instruction does, without the slots of locals, which the compiler gives out anew. */
    private fun describe(instruction: AbstractInsnNode): String? {
        if (instruction.opcode < 0)
            return null

        val operand = when (instruction) {
            is MethodInsnNode -> instruction.owner + instruction.name + instruction.desc
            is FieldInsnNode -> instruction.owner + instruction.name
            is TypeInsnNode -> instruction.desc
            is LdcInsnNode -> instruction.cst.toString()
            is IntInsnNode -> instruction.operand.toString()
            else -> ""
        }
        return "${instruction.opcode} $operand"
    }

    private fun readClass(jar: JarFile, name: String): ClassNode {
        val classNode = ClassNode(Opcodes.ASM9)
        jar.getInputStream(jar.getEntry(name)).use { ClassReader(it).accept(classNode, ClassReader.SKIP_FRAMES or ClassReader.SKIP_DEBUG) }
        return classNode
    }
}
