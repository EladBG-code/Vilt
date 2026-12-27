// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.loader.asm

import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.VarInsnNode
import xyz.bluspring.fork.mm.api.ClassTinkerers
import xyz.bluspring.kilt.loader.remap.KiltRemapper

/**
 * In NeoForge the parts of the ender dragon are a `PartEntity`, like the parts of mods' entities, and mods use that
 * to get from the part that was hit to the dragon itself. A mixin can't change what a class extends.
 */
class DragonPartEarlyRiser : Runnable {
    override fun run() {
        val entity = KiltRemapper.remapClass("net/minecraft/world/entity/Entity")
        val dragon = KiltRemapper.remapClass("net/minecraft/world/entity/boss/enderdragon/EnderDragon")
        val dragonPart = KiltRemapper.remapClass("net/minecraft/world/entity/boss/EnderDragonPart")
        val partEntity = "net/neoforged/neoforge/entity/PartEntity"

        ClassTinkerers.addTransformation(dragonPart) { classNode ->
            classNode.superName = partEntity
            classNode.signature = "L$partEntity<L$dragon;>;"

            for (constructor in classNode.methods.filter { it.name == "<init>" }) {
                val instructions = constructor.instructions
                val superCall = instructions.first { it is MethodInsnNode && it.opcode == Opcodes.INVOKESPECIAL && it.owner == entity && it.name == "<init>" }
                val thisLoad = instructions.first { it is VarInsnNode && it.opcode == Opcodes.ALOAD && it.`var` == 0 }

                // super(dragon.getType(), dragon.level()) becomes super(dragon)
                while (thisLoad.next !== superCall)
                    instructions.remove(thisLoad.next)

                instructions.insert(thisLoad, VarInsnNode(Opcodes.ALOAD, 1))
                instructions.set(superCall, MethodInsnNode(Opcodes.INVOKESPECIAL, partEntity, "<init>", "(L$entity;)V", false))
            }
        }
    }
}
