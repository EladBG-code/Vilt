// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.loader.remap.fixers

import com.google.common.collect.HashMultimap
import net.fabricmc.loader.api.FabricLoader
import org.objectweb.asm.Handle
import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.*
import xyz.bluspring.kilt.api.remapping.InsnConflictRemapProvider
import xyz.bluspring.kilt.loader.remap.KiltRemapper
import java.util.*

object WorkaroundFixer : GenericClassFixer {
    private val insnConflictRemapProviders = ServiceLoader.load(InsnConflictRemapProvider::class.java).toList()

    private val mappingResolver = FabricLoader.getInstance().mappingResolver

    /** The name a method has in Vilt, if it can't have the one from NeoForge because another mod's method has it. */
    fun remapMethod(owner: String, name: String, descriptor: String): String {
        return insnConflictRemapProviders
            .map { it.remapMethod(owner, name, descriptor) }
            .firstOrNull { it != name }
            ?: name
    }

    private val customSlotMapped = KiltRemapper.remapClass("net/minecraft/client/gui/screens/inventory/CreativeModeInventoryScreen\$CustomCreativeSlot")

    override fun fixClass(classNode: ClassNode) {
        val methodReplace = mutableListOf<MethodNode>()

        for (method in classNode.methods) {
            val newNodeMap = mutableMapOf<AbstractInsnNode, AbstractInsnNode>()
            val additionalNodes = HashMultimap.create<AbstractInsnNode, AbstractInsnNode>()

            insnRemap@for (insnNode in method.instructions) {
                // Handle remaps through the additional remap providers first
                if (insnNode is MethodInsnNode) {
                    for (provider in insnConflictRemapProviders) {
                        val remapped = provider.remapMethod(insnNode.owner, insnNode.name, insnNode.desc)

                        if (remapped != insnNode.name) {
                            KiltRemapper.logger.debug("Provider ${provider::class.java.name} remapped method ${insnNode.owner}#${insnNode.name}${insnNode.desc} to $remapped")

                            val node = MethodInsnNode(insnNode.opcode, insnNode.owner, remapped, insnNode.desc)
                            newNodeMap[insnNode] = node

                            continue@insnRemap
                        }
                    }
                } else if (insnNode is FieldInsnNode) {
                    for (provider in insnConflictRemapProviders) {
                        val remapped = provider.remapField(insnNode.owner, insnNode.name, insnNode.desc)

                        if (remapped != insnNode.name) {
                            KiltRemapper.logger.debug("Provider ${provider::class.java.name} remapped field ${insnNode.owner}#${insnNode.name}${insnNode.desc} to $remapped")

                            val node = FieldInsnNode(insnNode.opcode, insnNode.owner, remapped, insnNode.desc)
                            newNodeMap[insnNode] = node

                            continue@insnRemap
                        }
                    }
                } else if (insnNode is InvokeDynamicInsnNode) {
                    val newArgs = arrayOfNulls<Any>(insnNode.bsmArgs.size)
                    for ((i, arg) in insnNode.bsmArgs.withIndex()) {
                        if (arg is Handle) {
                            var newName = arg.name

                            for (provider in insnConflictRemapProviders) {
                                val remapped = provider.remapMethod(arg.owner, arg.name, arg.desc)

                                if (remapped != arg.name) {
                                    KiltRemapper.logger.debug("Provider ${provider::class.java.name} remapped dynamic method ${arg.owner}#${arg.name}${arg.desc} to $remapped")
                                    newName = remapped

                                    break
                                }
                            }

                            if (newName != arg.name) {
                                newArgs[i] = Handle(arg.tag, arg.owner, newName, arg.desc, arg.isInterface)
                                continue
                            }
                        }

                        newArgs[i] = arg
                    }

                    insnNode.bsmArgs = newArgs
                }

                when (insnNode) {
                    is MethodInsnNode if insnNode.owner == "java/lang/System" && insnNode.name == "exit" && insnNode.desc == "(I)V" -> {
                        // See: KiltHelper.handleSystemExit()
                        newNodeMap[insnNode] = MethodInsnNode(Opcodes.INVOKESTATIC, "xyz/bluspring/kilt/util/KiltHelper", "handleSystemExit", insnNode.desc)
                    }

                    // FerriteCore looks for this field in the code of its class by itself, and stops the game without it.
                    is LdcInsnNode if classNode.name == "malte0811/ferritecore/PlatformHooks" && insnNode.cst == "values" -> {
                        newNodeMap[insnNode] = LdcInsnNode(KiltRemapper.enhancedRemapper.mapFieldName(
                            "net/minecraft/world/level/block/state/StateHolder", "values", "Lit/unimi/dsi/fastutil/objects/Reference2ObjectArrayMap;"
                        ))
                    }

                    is TypeInsnNode if insnNode.opcode == Opcodes.INSTANCEOF && insnNode.desc == "org/violetmoon/quark/mixin/mixins/client/accessor/AccessorCustomCreativeSlot" -> {
                        newNodeMap[insnNode] = TypeInsnNode(Opcodes.INSTANCEOF, customSlotMapped)
                    }

                    is TypeInsnNode if insnNode.opcode == Opcodes.NEW
                        && insnNode.desc == KiltRemapper.remapClass("net/minecraft/world/item/crafting/Ingredient")
                    -> {
                        var currentInsn = insnNode.next
                        while (currentInsn != null && (currentInsn !is MethodInsnNode || currentInsn.opcode != Opcodes.INVOKESPECIAL || currentInsn.owner != insnNode.desc || currentInsn.desc != "(Lnet/neoforged/neoforge/common/crafting/ICustomIngredient;)V")) {
                            currentInsn = currentInsn.next
                        }

                        if (currentInsn != null)
                            newNodeMap[insnNode] = TypeInsnNode(Opcodes.NEW, "xyz/bluspring/kilt/workarounds/resource/KiltCustomIngredient")
                    }

                    is MethodInsnNode if insnNode.opcode == Opcodes.INVOKESPECIAL
                        && insnNode.owner == KiltRemapper.remapClass("net/minecraft/world/item/crafting/Ingredient") && insnNode.name == "<init>"
                        && insnNode.desc == "(Lnet/neoforged/neoforge/common/crafting/ICustomIngredient;)V" -> {
                        newNodeMap[insnNode] = MethodInsnNode(
                            insnNode.opcode,
                            "xyz/bluspring/kilt/workarounds/resource/KiltCustomIngredient",
                            insnNode.name,
                            insnNode.desc,
                            insnNode.itf
                        )

                        additionalNodes.put(insnNode, TypeInsnNode(Opcodes.CHECKCAST, insnNode.owner))
                    }
                }
            }

            if (newNodeMap.isNotEmpty()) {
                for ((oldNode, newNode) in newNodeMap) {
                    for (node in additionalNodes[oldNode]) {
                        method.instructions.insert(oldNode, node)
                    }

                    method.instructions.set(oldNode, newNode)
                }

                methodReplace.add(method)
            }
        }

        classNode.methods.removeIf { methodReplace.any { a -> it.name == a.name && a.desc == it.desc } }
        classNode.methods.addAll(methodReplace)
    }
}
