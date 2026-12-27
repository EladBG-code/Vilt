// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.loader.asm

import net.fabricmc.loader.api.FabricLoader
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type
import org.objectweb.asm.tree.*
import xyz.bluspring.fork.mm.api.ClassTinkerers

/**
 * NeoForge took the `static` off two methods of the game's data providers, so that a mod's own provider can change what
 * they do. A class can't have both kinds under one name, and mods' providers call and override the kind NeoForge has.
 */
class DataProviderEarlyRiser : Runnable {
    private val mappingResolver = FabricLoader.getInstance().mappingResolver

    override fun run() {
        // RecipeProvider.generateForEnabledBlockFamilies(RecipeOutput, FeatureFlagSet), called by VanillaRecipeProvider
        removeStatic("class_2446", "method_46207", "(Lnet/minecraft/class_8790;Lnet/minecraft/class_7699;)V", "class_7803")
        // EntityLootSubProvider.canHaveLootTable(EntityType), called by the class itself
        removeStatic("class_7789", "method_46027", "(Lnet/minecraft/class_1299;)Z", "class_7789")
    }

    private fun removeStatic(owner: String, name: String, descriptor: String, vararg callers: String) {
        val mappedName = mappingResolver.mapMethodName("intermediary", "net.minecraft.$owner", name, descriptor)
        val mappedDescriptor = descriptor.replace(Regex("L([^;]+);")) { "L${mapClass(it.groupValues[1])};" }

        ClassTinkerers.addTransformation(mapClass("net/minecraft/$owner")) { classNode ->
            val method = classNode.methods.first { it.name == mappedName && it.desc == mappedDescriptor }

            method.access = method.access and Opcodes.ACC_STATIC.inv()

            // The arguments move up by one, to make room for `this`.
            for (instruction in method.instructions) {
                when (instruction) {
                    is VarInsnNode -> instruction.`var`++
                    is IincInsnNode -> instruction.`var`++
                    is FrameNode -> if (instruction.type == Opcodes.F_NEW || instruction.type == Opcodes.F_FULL)
                        instruction.local = listOf<Any>(classNode.name) + instruction.local.orEmpty()
                }
            }

            method.localVariables?.forEach { it.index++ }
            method.maxLocals++
        }

        for (caller in callers) {
            ClassTinkerers.addTransformation(mapClass("net/minecraft/$caller")) { classNode ->
                for (method in classNode.methods) {
                    for (call in method.instructions.filter { it is MethodInsnNode && it.opcode == Opcodes.INVOKESTATIC && it.name == mappedName && it.desc == mappedDescriptor }) {
                        // Puts `this` below the arguments that are already on the stack.
                        method.instructions.insertBefore(call, InsnList().apply {
                            add(VarInsnNode(Opcodes.ALOAD, 0))

                            if (Type.getArgumentTypes(mappedDescriptor).size == 1) {
                                add(InsnNode(Opcodes.SWAP))
                            } else {
                                add(InsnNode(Opcodes.DUP_X2))
                                add(InsnNode(Opcodes.POP))
                            }
                        })

                        (call as MethodInsnNode).opcode = Opcodes.INVOKEVIRTUAL
                    }

                    method.maxStack += 2
                }
            }
        }
    }

    private fun mapClass(name: String) = mappingResolver.mapClassName("intermediary", name.replace('/', '.')).replace('.', '/')
}
