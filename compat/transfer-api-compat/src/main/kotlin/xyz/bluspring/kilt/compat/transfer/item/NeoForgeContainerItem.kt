// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.compat.transfer.item

import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext
import net.minecraft.world.item.ItemStack
import xyz.bluspring.kilt.compat.transfer.Transfers
import java.util.concurrent.ConcurrentHashMap

/**
 * An item of a NeoForge mod that something can be put into (a tank, a battery, a bag), in a slot of Fabric.
 *
 * The mod changes the very stack that it is asked about. Fabric never hands out the one in its slot, only copies. So a
 * copy is changed, and then the item in the slot is swapped for what has become of the copy. That is undone by itself
 * when the transaction fails.
 */
internal abstract class NeoForgeContainerItem<H : Any>(private val context: ContainerItemContext) {
    /** Asks the mod about the item. */
    protected abstract fun find(stack: ItemStack): H?

    /** What is inside, in a form that can be compared with what is inside later. */
    protected abstract fun getContents(handler: H): Any

    /** The item once its contents have changed. [stack] is the one that the handler was found for. */
    protected open fun getContainer(handler: H, stack: ItemStack): ItemStack = stack

    /** The contents as they are now, only for looking at. */
    fun peek(): H? {
        val item = context.itemVariant
        return if (item.isBlank) null else find(item.toStack())
    }

    /**
     * @param move moves something in or out (or only looks how much it would be) and answers with the amount
     * @param undo moves that amount back
     * @return the amount, or null when this is not the way to do it because the contents are not kept on the stack
     */
    fun move(transaction: TransactionContext, move: (handler: H, simulate: Boolean) -> Int, undo: (handler: H, amount: Int) -> Unit): Int? {
        val item = context.itemVariant

        if (item.isBlank)
            return 0

        val stack = item.toStack()
        val handler = find(stack) ?: return 0

        if (move(handler, true) <= 0)
            return 0

        if (keptElsewhere[handler.javaClass] == true)
            return null

        val before = getContents(handler)
        var moved = 0
        var elsewhere = false

        Transfers.outsideOfTransaction {
            moved = move(handler, false)

            // Nobody has touched the item in the slot yet. If its contents have changed all the same, then the mod keeps
            // them somewhere else, in the save of the world for one, and they would not go back with the transaction.
            elsewhere = moved > 0 && keptElsewhere.computeIfAbsent(handler.javaClass) {
                find(item.toStack())?.let(::getContents) != before
            }

            if (elsewhere)
                undo(handler, moved)
        }

        if (elsewhere)
            return null

        if (moved <= 0 || !swap(item, getContainer(handler, stack), transaction))
            return 0

        return moved
    }

    private fun swap(item: ItemVariant, result: ItemStack, transaction: TransactionContext): Boolean {
        if (item.matches(result)) // It never runs out, or never gets full.
            return true

        if (result.isEmpty) // It was used up.
            return context.extract(item, 1L, transaction) == 1L

        return context.exchange(ItemVariant.of(result), 1L, transaction) == 1L
    }

    companion object {
        private val keptElsewhere = ConcurrentHashMap<Class<*>, Boolean>()
    }
}
