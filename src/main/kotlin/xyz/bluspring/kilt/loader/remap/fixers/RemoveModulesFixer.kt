// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.loader.remap.fixers

import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.AbstractInsnNode
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.TypeInsnNode

// Wraps all calls relating to "layer.findModule().orElseThrow()", to services that are looked for in a layer,
// and to "loader instanceof TransformingClassLoader"
object RemoveModulesFixer : GenericClassFixer {
    override fun fixClass(classNode: ClassNode) {
        for (methodNode in classNode.methods) {
            val afterInsns = mutableListOf<AbstractInsnNode>()

            for (insnNode in methodNode.instructions.toArray()) {
                if (insnNode is MethodInsnNode && insnNode.opcode == Opcodes.INVOKEVIRTUAL && insnNode.owner == "java/lang/ModuleLayer" && insnNode.name == "findModule") {
                    afterInsns.add(insnNode)
                } else if (insnNode is MethodInsnNode && insnNode.opcode == Opcodes.INVOKESTATIC && insnNode.owner == "java/util/ServiceLoader" && insnNode.desc == "(Ljava/lang/ModuleLayer;Ljava/lang/Class;)Ljava/util/ServiceLoader;") {
                    insnNode.owner = "xyz/bluspring/kilt/util/KiltHelper"
                    insnNode.name = "loadServices"
                } else if (insnNode is TypeInsnNode && insnNode.opcode == Opcodes.INSTANCEOF && insnNode.desc == "cpw/mods/modlauncher/TransformingClassLoader") {
                    methodNode.instructions.set(insnNode, MethodInsnNode(Opcodes.INVOKESTATIC, "xyz/bluspring/kilt/util/KiltHelper", "isGameClassLoader", "(Ljava/lang/Object;)Z", false))
                }
            }

            for (insnNode in afterInsns) {
                methodNode.instructions.set(insnNode, MethodInsnNode(Opcodes.INVOKESTATIC, "xyz/bluspring/kilt/util/KiltHelper", "findModuleOrUnnamed", "(Ljava/lang/ModuleLayer;Ljava/lang/String;)Ljava/util/Optional;", false))
            }
        }
    }
}
