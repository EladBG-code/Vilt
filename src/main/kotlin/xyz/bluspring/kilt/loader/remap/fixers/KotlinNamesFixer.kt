// Written for Vilt, 28 December 2026.
package xyz.bluspring.kilt.loader.remap.fixers

import org.objectweb.asm.commons.Remapper
import org.objectweb.asm.tree.AbstractInsnNode
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.LdcInsnNode
import org.objectweb.asm.tree.MethodInsnNode

/**
 * Converts the classes that Kotlin's compiler writes down for its own reflection: in the `kotlin.Metadata` of a class, and in the signature
 * that every reference to a function or a property is given (`Species::name`).
 *
 * To everything else they are ordinary text. Kotlin's reflection would look for Minecraft's classes under Mojang's names (Cobblemon).
 */
object KotlinNamesFixer {
    private const val METADATA = "Lkotlin/Metadata;"
    private const val KOTLIN = "kotlin/jvm/internal/"

    // The name of the function or property, and its signature
    private const val NAME_AND_SIGNATURE = "Ljava/lang/String;Ljava/lang/String;"

    private const val CLASS = "L[^;()\\[]+;"
    private const val TYPE = "\\[*(?:[BCDFIJSZ]|$CLASS)"
    private val classShape = Regex("\\[*$CLASS")
    private val methodShape = Regex("\\((?:$TYPE)*\\)(?:V|$TYPE)")

    fun fixClass(classNode: ClassNode, remapper: Remapper) {
        val metadata = classNode.visibleAnnotations?.firstOrNull { it.desc == METADATA }?.values ?: return

        // The names and the values take turns
        for (i in 0 until metadata.size - 1 step 2) {
            val value = metadata[i + 1]

            if (metadata[i] == "d2" && value is List<*>) {
                metadata[i + 1] = value.map { if (it is String) convert(it, remapper) else it }
            }
        }

        for (method in classNode.methods) {
            for (call in method.instructions) {
                if (call is MethodInsnNode && call.name == "<init>" && call.owner.startsWith(KOTLIN) && call.desc.contains(NAME_AND_SIGNATURE)) {
                    val signature = findSignature(call) ?: continue
                    val text = signature.cst as String
                    val start = text.indexOf('(')

                    if (start > 0) {
                        signature.cst = text.substring(0, start) + convert(text.substring(start), remapper)
                    }
                }
            }
        }
    }

    /**
     * The last text that is given to a reference, only flags come after it.
     */
    private fun findSignature(call: MethodInsnNode): LdcInsnNode? {
        return generateSequence<AbstractInsnNode>(call.previous) { it.previous }
            .filter { it.opcode != -1 }
            .take(2)
            .firstOrNull { it is LdcInsnNode && it.cst is String } as LdcInsnNode?
    }

    private fun convert(text: String, remapper: Remapper): String {
        return when {
            classShape.matches(text) -> remapper.mapDesc(text)
            methodShape.matches(text) -> remapper.mapMethodDesc(text)
            else -> text
        }
    }
}
