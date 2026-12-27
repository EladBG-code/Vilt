// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.loader.asm

import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.FieldInsnNode
import org.objectweb.asm.tree.InsnList
import org.objectweb.asm.tree.InsnNode
import org.objectweb.asm.tree.JumpInsnNode
import org.objectweb.asm.tree.LabelNode
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.MethodNode
import org.objectweb.asm.tree.VarInsnNode
import xyz.bluspring.fork.mm.api.ClassTinkerers
import xyz.bluspring.kilt.loader.remap.KiltRemapper

/**
 * In NeoForge every mob can shoot with a bow or a crossbow through Minecraft's goals, in Minecraft only a monster can,
 * and the mixins of Fabric mods look for the code for monsters. So that code stays as it is, and a copy of it in the
 * same class works for all other mobs.
 */
class RangedGoalEarlyRiser : Runnable {
    private val mob = KiltRemapper.remapClass("net/minecraft/world/entity/Mob")
    private val monster = KiltRemapper.remapClass("net/minecraft/world/entity/monster/Monster")

    override fun run() {
        for (name in listOf("RangedBowAttackGoal", "RangedCrossbowAttackGoal")) {
            val goal = "net/minecraft/world/entity/ai/goal/$name"
            val names = KiltRemapper.mojIntermediaryMapping.getClass(goal)!!.methods.associate { it.mapped to it.original }
            ClassTinkerers.addTransformation(KiltRemapper.remapClass(goal)) { openToAllMobs(it, names) }
        }
    }

    private fun openToAllMobs(goal: ClassNode, names: Map<String, String>) {
        val monsterField = goal.fields.single { it.desc == "L$monster;" }

        for (method in goal.methods.toList()) {
            val stores = method.instructions.filterIsInstance<FieldInsnNode>().filter { it.name == monsterField.name && it.desc == monsterField.desc }
            if (stores.isEmpty())
                continue

            val isConstructor = method.name == "<init>"
            val copyName = if (isConstructor) method.name else "kilt\$" + (names[method.name] ?: method.name)
            val copyAccess = if (isConstructor) method.access else Opcodes.ACC_PRIVATE
            val copy = MethodNode(copyAccess, copyName, method.desc.replace("L$monster;", "L$mob;"), null, method.exceptions.toTypedArray())
            method.accept(copy)
            goal.methods.add(copy)

            for (insn in copy.instructions) {
                if (insn is FieldInsnNode && insn.name == monsterField.name && insn.desc == monsterField.desc) {
                    insn.name = "mob"
                    insn.desc = "L$mob;"
                } else if (insn is MethodInsnNode && insn.owner == monster) {
                    insn.owner = mob
                }
            }

            if (isConstructor) {
                // Mods find a monster in NeoForge's field too.
                method.instructions.insert(stores.single(), InsnList().apply {
                    this.add(VarInsnNode(Opcodes.ALOAD, 0))
                    this.add(VarInsnNode(Opcodes.ALOAD, 1))
                    this.add(FieldInsnNode(Opcodes.PUTFIELD, goal.name, "mob", "L$mob;"))
                })
            } else {
                val forMonsters = LabelNode()

                // None of these methods has a parameter.
                method.instructions.insert(InsnList().apply {
                    this.add(VarInsnNode(Opcodes.ALOAD, 0))
                    this.add(FieldInsnNode(Opcodes.GETFIELD, goal.name, monsterField.name, monsterField.desc))
                    this.add(JumpInsnNode(Opcodes.IFNONNULL, forMonsters))
                    this.add(VarInsnNode(Opcodes.ALOAD, 0))
                    this.add(MethodInsnNode(Opcodes.INVOKESPECIAL, goal.name, copy.name, copy.desc, false))
                    this.add(InsnNode(Type.getReturnType(method.desc).getOpcode(Opcodes.IRETURN)))
                    this.add(forMonsters)
                })
            }
        }
    }
}
