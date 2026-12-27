// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.loader.remap.fixers

import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.MethodNode
import xyz.bluspring.kilt.loader.remap.KiltRemapper
import xyz.bluspring.kilt.loader.remap.MethodNames

/**
 * Where an interface asks for a method of a mod's class by another name than the class has it under, adds a method with that name that calls
 * the class's own. [MethodNames] says why there can be two.
 */
object SecondNameFixer : GenericClassFixer {
    override fun fixClass(classNode: ClassNode) {
        val remapper = KiltRemapper.enhancedRemapper

        for ((interfaceName, originalName, originalDescriptor) in remapper.secondNames(classNode.name)) {
            val name = remapper.mapMethodName(interfaceName, originalName, originalDescriptor)
            val ownName = remapper.mapMethodName(classNode.name, originalName, originalDescriptor)
            val descriptor = remapper.mapMethodDesc(originalDescriptor)

            if (name != ownName && classNode.methods.none { it.name == name && it.desc == descriptor })
                classNode.methods.add(createCall(classNode, name, ownName, descriptor))
        }
    }

    private fun createCall(classNode: ClassNode, name: String, ownName: String, descriptor: String): MethodNode {
        // Not marked as a bridge: Mixin refuses a mixin with a bridge where the target has another method of that name.
        val method = MethodNode(Opcodes.ACC_PUBLIC or Opcodes.ACC_SYNTHETIC, name, descriptor, null, null)
        val isInterface = classNode.access and Opcodes.ACC_INTERFACE != 0

        method.visitVarInsn(Opcodes.ALOAD, 0)
        var size = 1
        for (argument in Type.getArgumentTypes(descriptor)) {
            method.visitVarInsn(argument.getOpcode(Opcodes.ILOAD), size)
            size += argument.size
        }

        val returned = Type.getReturnType(descriptor)
        method.visitMethodInsn(if (isInterface) Opcodes.INVOKEINTERFACE else Opcodes.INVOKEVIRTUAL, classNode.name, ownName, descriptor, isInterface)
        method.visitInsn(returned.getOpcode(Opcodes.IRETURN))
        method.visitMaxs(maxOf(size, returned.size), size)
        return method
    }
}
