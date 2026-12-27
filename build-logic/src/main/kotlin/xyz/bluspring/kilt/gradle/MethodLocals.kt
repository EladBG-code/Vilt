// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.gradle

import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type
import org.objectweb.asm.tree.AbstractInsnNode
import org.objectweb.asm.tree.FieldInsnNode
import org.objectweb.asm.tree.FrameNode
import org.objectweb.asm.tree.IincInsnNode
import org.objectweb.asm.tree.IntInsnNode
import org.objectweb.asm.tree.InvokeDynamicInsnNode
import org.objectweb.asm.tree.JumpInsnNode
import org.objectweb.asm.tree.LabelNode
import org.objectweb.asm.tree.LdcInsnNode
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.MethodNode
import org.objectweb.asm.tree.TypeInsnNode
import org.objectweb.asm.tree.VarInsnNode
import java.lang.reflect.Modifier
import java.util.IdentityHashMap

/**
 * The local variables of a method, and which of them each instruction uses.
 *
 * @param method read with expanded frames
 */
internal class MethodLocals(private val owner: String, private val method: MethodNode) {
    /** Can be seen by the instructions from [from] up to, but not including, [to]. */
    class Local(val name: String, val type: String, val slot: Int, val from: Int, val to: Int) {
        /** The numbers Mixin gives it among the locals of its type. It's more than one if a local in a lower slot comes or goes in the meantime. */
        val ordinals = sortedSetOf<Int>()
    }

    private val instructions = method.instructions.filter { it.opcode >= 0 }
    private val positions = IdentityHashMap<AbstractInsnNode, Int>().also {
        var position = 0
        for (node in method.instructions) {
            it[node] = position
            if (node.opcode >= 0)
                position++
        }
    }

    private val firstSlot = Type.getArgumentTypes(method.desc).sumOf { it.size } + if (Modifier.isStatic(method.access)) 0 else 1
    private val all = method.localVariables.orEmpty().map { Local(it.name, it.desc, it.index, position(it.start), position(it.end)) }

    val arguments = all.filter { it.slot < firstSlot && it.name != "this" }
    val locals by lazy { all.filter { it.slot >= firstSlot }.also { if (it.isNotEmpty()) countOrdinals(it) } }

    private fun position(label: LabelNode): Int = positions.getValue(label)

    private fun visible(slot: Int, position: Int): Local? = all.find { it.slot == slot && position >= it.from && position < it.to }

    /** The local that an instruction loads or stores. With its first value, a local can only be seen by the next instruction. */
    private fun usedBy(position: Int): Local? {
        val slot = when (val instruction = instructions[position]) {
            is VarInsnNode -> instruction.`var`
            is IincInsnNode -> instruction.`var`
            else -> return null
        }

        return visible(slot, position)
            ?: all.find { it.slot == slot && it.from == position + 1 && instructions[position].opcode in Opcodes.ISTORE..Opcodes.ASTORE }
    }

    /** Goes through the method the way Mixin does, which counts every slot that has a value, also those that javac made for its own use. */
    private fun countOrdinals(locals: List<Local>) {
        val slots = arrayOfNulls<String>(method.maxLocals + 1)
        var slot = 0
        if (!Modifier.isStatic(method.access))
            slots[slot++] = "L$owner;"
        for (type in Type.getArgumentTypes(method.desc)) {
            slots[slot] = type.descriptor
            slot += type.size
        }

        for (node in method.instructions) {
            val position = positions.getValue(node)

            if (node is FrameNode) {
                slots.fill(null)
                slot = 0
                for (local in node.local) {
                    val type = frameType(local)
                    slots[slot] = if (type == null) null else visible(slot, position)?.type ?: type
                    slot += if (local == Opcodes.LONG || local == Opcodes.DOUBLE) 2 else 1
                }
            } else if (node.opcode >= 0) {
                for (local in locals) {
                    if (position >= local.from && position < local.to)
                        local.ordinals.add((0 until local.slot).count { slots[it] == local.type })
                }

                if (node is VarInsnNode && node.opcode in Opcodes.ISTORE..Opcodes.ASTORE) {
                    slots[node.`var`] = usedBy(position)?.type ?: STORED_TYPES[node.opcode - Opcodes.ISTORE]
                    if (node.opcode == Opcodes.LSTORE || node.opcode == Opcodes.DSTORE)
                        slots[node.`var` + 1] = null
                }
            }
        }
    }

    private fun frameType(local: Any): String? = when (local) {
        Opcodes.TOP -> null
        Opcodes.INTEGER -> "I"
        Opcodes.FLOAT -> "F"
        Opcodes.LONG -> "J"
        Opcodes.DOUBLE -> "D"
        is String -> if (local.startsWith("[")) local else "L$local;"
        else -> UNKNOWN_TYPE
    }

    /** What an instruction does, without what another compiler may have done in another way: the slots of locals, and the direction of an `if`. */
    private fun describe(instruction: AbstractInsnNode): String {
        fun slot(slot: Int) = if (slot < firstSlot) slot.toString() else ""

        return when (instruction) {
            is VarInsnNode -> "local ${instruction.opcode} ${slot(instruction.`var`)}"
            is IincInsnNode -> "local + ${instruction.incr} ${slot(instruction.`var`)}"
            is MethodInsnNode -> "method ${instruction.owner}.${instruction.name}${instruction.desc}"
            is FieldInsnNode -> "field ${instruction.opcode} ${instruction.owner}.${instruction.name}"
            is TypeInsnNode -> "type ${instruction.opcode} ${instruction.desc}"
            is LdcInsnNode -> "constant ${instruction.cst}"
            is InvokeDynamicInsnNode -> "dynamic ${instruction.name}${instruction.desc}"
            is IntInsnNode -> "${instruction.opcode} ${instruction.operand}"
            is JumpInsnNode -> when (instruction.opcode) {
                Opcodes.GOTO -> "goto"
                in Opcodes.IF_ICMPEQ..Opcodes.IF_ACMPNE -> "if of two"
                else -> "if"
            }

            else -> instruction.opcode.toString()
        }
    }

    /** For each instruction of [other] the same one here, or -1. Of all the ways to lay the two side by side, this is the one where most is the same. */
    private fun align(other: MethodLocals): IntArray {
        val mine = instructions.map { describe(it) }
        val theirs = other.instructions.map { describe(it) }
        val same = IntArray(theirs.size) { -1 }

        val start = mine.zip(theirs).takeWhile { (a, b) -> a == b }.size
        val end = mine.drop(start).asReversed().zip(theirs.drop(start).asReversed()).takeWhile { (a, b) -> a == b }.size
        for (i in 0 until start)
            same[i] = i
        for (i in 1..end)
            same[theirs.size - i] = mine.size - i

        val rows = mine.size - start - end
        val columns = theirs.size - start - end
        if (rows.toLong() * columns > MAX_COMPARISONS)
            return same

        // What a rare instruction agrees on says more than two loads of a local.
        val weights = theirs.map { if (it[0].isDigit() || it.startsWith("if") || it == "goto") 1 else if (it.startsWith("local")) 2 else 4 }
        val best = Array(rows + 1) { IntArray(columns + 1) }
        for (row in rows - 1 downTo 0) {
            for (column in columns - 1 downTo 0) {
                best[row][column] = maxOf(best[row + 1][column], best[row][column + 1])
                if (mine[start + row] == theirs[start + column])
                    best[row][column] = maxOf(best[row][column], best[row + 1][column + 1] + weights[start + column])
            }
        }

        var row = 0
        var column = 0
        while (row < rows && column < columns) {
            if (mine[start + row] == theirs[start + column] && best[row][column] == best[row + 1][column + 1] + weights[start + column])
                same[start + column++] = start + row++
            else if (best[row][column] == best[row + 1][column])
                row++
            else
                column++
        }
        return same
    }

    /**
     * For the locals of [other], the same method compiled again, which of the locals here they are. The two are laid side by side, and what both
     * load or store at the same place is the same local. One that the other method has added isn't in the answer, nor is one that is in doubt.
     */
    fun match(other: MethodLocals): Map<Local, Local> {
        val votes = mutableMapOf<Local, MutableMap<Local, Int>>()
        align(other).forEachIndexed { theirPosition, myPosition ->
            val theirs = other.usedBy(theirPosition)
            if (myPosition < 0 || theirs == null || theirs.slot < other.firstSlot)
                return@forEachIndexed

            val mine = usedBy(myPosition)
            if (mine != null && mine.type == theirs.type)
                votes.getOrPut(theirs) { mutableMapOf() }.merge(mine, 1, Int::plus)
        }

        return buildMap {
            for ((theirs, candidates) in votes) {
                val (mine, count) = candidates.maxBy { it.value }
                if (count * 2 > candidates.values.sum())
                    put(theirs, mine)
            }
        }
    }

    private companion object {
        /** An object of which only the next frame tells the type. No local that can be asked for has it. */
        const val UNKNOWN_TYPE = "?"
        val STORED_TYPES = listOf("I", "J", "F", "D", UNKNOWN_TYPE)

        /** Only the static initialiser of `Blocks` is larger. */
        const val MAX_COMPARISONS = 40_000_000L
    }
}
