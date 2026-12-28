// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.gradle

import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Handle
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type
import org.objectweb.asm.tree.AbstractInsnNode
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.FieldInsnNode
import org.objectweb.asm.tree.FrameNode
import org.objectweb.asm.tree.IntInsnNode
import org.objectweb.asm.tree.InvokeDynamicInsnNode
import org.objectweb.asm.tree.LdcInsnNode
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.MethodNode
import org.objectweb.asm.tree.TypeInsnNode
import java.io.File

/**
 * Makes `KiltHelper.hasMethodOverride` cheap enough to ask about every block and every entity.
 *
 * A call makes an array of the parameter types, a key out of it, and looks the key up in a map. On a busy server that was
 * half of all the memory that was filled. But one place always asks the same question, so in the finished classes the call
 * is an `invokedynamic`: Java goes to `KiltHelper.bindMethodOverride` once for each place, and from then on straight to the
 * answers of that question.
 *
 * Where the name is worked out while the game runs, the call stays as it is.
 */
object OverrideQuestions {
    private const val HELPER = "xyz/bluspring/kilt/util/KiltHelper"

    /** Each question, and the method of the helper that binds it. */
    private val BINDERS = mapOf(
        "hasMethodOverride" to "bindMethodOverride",
        "hasMethodOverrideWithReturnType" to "bindMethodOverrideWithReturnType"
    )

    private const val BINDER_DESC = "(Ljava/lang/invoke/MethodHandles\$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;" +
        "Ljava/lang/Class;Ljava/lang/invoke/MethodType;)Ljava/lang/invoke/CallSite;"

    /** Changes the class files under [classes] where they are, and says how many questions it bound. */
    fun bindAll(classes: File): Int {
        return classes.walk().filter { it.extension == "class" }.sumOf { file ->
            val bytes = file.readBytes()
            if (!asks(bytes))
                return@sumOf 0

            val classNode = ClassNode(Opcodes.ASM9)
            ClassReader(bytes).accept(classNode, 0)

            val bound = classNode.methods.sumOf { bind(it) }
            if (bound > 0) {
                val writer = ClassWriter(0)
                classNode.accept(writer)
                file.writeBytes(writer.toByteArray())
            }

            bound
        }
    }

    // Most classes ask nothing, and reading them whole takes long.
    private fun asks(bytes: ByteArray): Boolean {
        return bytes.toString(Charsets.ISO_8859_1).let { "hasMethodOverride" in it && HELPER in it }
    }

    private fun bind(method: MethodNode): Int {
        var bound = 0

        for (call in method.instructions.toArray()) {
            if (call !is MethodInsnNode || call.owner != HELPER)
                continue

            val binder = BINDERS[call.name] ?: continue
            val question = Question.read(call) ?: continue

            question.constants.forEach { method.instructions.remove(it) }
            method.instructions.set(call, InvokeDynamicInsnNode(
                question.methodName, "(L$HELPER;Ljava/lang/Class;)Z", Handle(Opcodes.H_INVOKESTATIC, HELPER, binder, BINDER_DESC, false),
                question.superClass, question.signature
            ))
            bound++
        }

        return bound
    }

    private class Question(val superClass: Type, val methodName: String, val signature: Type, val constants: List<AbstractInsnNode>) {
        companion object {
            /**
             * Reads the arguments from the last to the second. The first is the class that is asked about, which is no constant.
             * It stops where two ways through the code meet: an argument before that place depends on something.
             */
            fun read(call: MethodInsnNode): Question? {
                val before = generateSequence(call.previous) { it.previous }.takeWhile { it !is FrameNode }.filter { it.opcode >= 0 }.iterator()
                val constants = mutableListOf<AbstractInsnNode>()

                fun next() = if (before.hasNext()) before.next().also { constants.add(it) } else null
                fun type(): Type? = when (val insn = next()) {
                    is LdcInsnNode -> insn.cst as? Type
                    is FieldInsnNode -> PRIMITIVES[insn.owner].takeIf { insn.name == "TYPE" }
                    else -> null
                }

                // new Class[] { A.class, B.class } is, from its end: AASTORE, the class, its index, DUP for each, and then the size.
                val parameters = ArrayDeque<Type>()
                var insn = next()
                while (insn?.opcode == Opcodes.AASTORE) {
                    parameters.addFirst(type() ?: return null)
                    next()
                    if (next()?.opcode != Opcodes.DUP)
                        return null
                    insn = next()
                }

                if (insn?.opcode != Opcodes.ANEWARRAY || (insn as TypeInsnNode).desc != "java/lang/Class" || number(next()) != parameters.size)
                    return null

                val returnType = if (call.name == "hasMethodOverride") Type.VOID_TYPE else type() ?: return null
                val methodName = (next() as? LdcInsnNode)?.cst as? String ?: return null
                val superClass = type() ?: return null

                return Question(superClass, methodName, Type.getMethodType(returnType, *parameters.toTypedArray()), constants)
            }

            private fun number(insn: AbstractInsnNode?) = if (insn is IntInsnNode) insn.operand else insn?.opcode?.minus(Opcodes.ICONST_0)

            private val PRIMITIVES = mapOf(
                "java/lang/Void" to Type.VOID_TYPE,
                "java/lang/Boolean" to Type.BOOLEAN_TYPE,
                "java/lang/Character" to Type.CHAR_TYPE,
                "java/lang/Byte" to Type.BYTE_TYPE,
                "java/lang/Short" to Type.SHORT_TYPE,
                "java/lang/Integer" to Type.INT_TYPE,
                "java/lang/Float" to Type.FLOAT_TYPE,
                "java/lang/Long" to Type.LONG_TYPE,
                "java/lang/Double" to Type.DOUBLE_TYPE
            )
        }
    }
}
