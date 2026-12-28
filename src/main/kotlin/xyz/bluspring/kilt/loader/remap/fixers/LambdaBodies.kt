// Written for Vilt, 25 December 2026.
package xyz.bluspring.kilt.loader.remap.fixers

import org.objectweb.asm.Handle
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type
import org.objectweb.asm.tree.AbstractInsnNode
import org.objectweb.asm.tree.InvokeDynamicInsnNode
import java.lang.invoke.LambdaMetafactory

/**
 * The compiler moves the body of a lambda into a method of its own, and leaves an instruction that points to that method.
 * Whatever renames, moves or marks methods has to follow it.
 */
object LambdaBodies {
    /** The Java method that makes the lambdas, the way a class file points to it. */
    private val METAFACTORY = LambdaMetafactory::class.java.methods.single { it.name == "metafactory" }.let {
        Handle(Opcodes.H_INVOKESTATIC, Type.getInternalName(it.declaringClass), it.name, Type.getMethodDescriptor(it), false)
    }

    /**
     * The method with the body of the lambda that [instruction] makes, or null if it makes none or the body is not in the
     * class [owner]. For a method reference (`this::something`) it is the method referred to.
     *
     * It is the second argument of the instruction, so that is the one to replace.
     */
    @JvmStatic
    fun find(instruction: AbstractInsnNode, owner: String): Handle? {
        return find(instruction)?.takeIf { it.owner == owner }
    }

    /** The same, whatever class the body is in. */
    @JvmStatic
    fun find(instruction: AbstractInsnNode): Handle? {
        if (instruction !is InvokeDynamicInsnNode || instruction.bsm != METAFACTORY)
            return null

        return instruction.bsmArgs[1] as Handle
    }
}
