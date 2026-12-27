// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.compat.transfer.item

import com.google.common.collect.MapMaker
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant
import net.fabricmc.fabric.api.transfer.v1.storage.SlottedStorage
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView
import net.fabricmc.fabric.api.transfer.v1.storage.base.ResourceAmount
import net.fabricmc.fabric.api.transfer.v1.storage.base.SingleSlotStorage
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext
import net.fabricmc.fabric.api.transfer.v1.transaction.base.SnapshotParticipant
import net.minecraft.world.item.Item
import net.neoforged.neoforge.items.IItemHandler
import net.neoforged.neoforge.items.ItemHandlerHelper
import org.slf4j.LoggerFactory
import xyz.bluspring.kilt.compat.transfer.Transfers
import kotlin.math.abs

class NeoForgeSlottedStorage private constructor(val handler: IItemHandler) : SnapshotParticipant<Map<Int, ResourceAmount<ItemVariant>>>(), SlottedStorage<ItemVariant> {
    /**
     * What the open transaction was promised, by slot: above zero is still to be put in, below zero still to be taken
     * out. The handler does not know of it and answers as if nothing had happened, so whoever asks it something has to
     * count this in.
     */
    private var promised: Map<Int, ResourceAmount<ItemVariant>> = emptyMap()

    @Suppress("UNCHECKED_CAST")
    override fun iterator(): MutableIterator<StorageView<ItemVariant>> {
        return slots.iterator() as MutableIterator<StorageView<ItemVariant>>
    }

    override fun getSlotCount(): Int {
        return handler.slots
    }

    override fun getSlot(slot: Int): SingleSlotStorage<ItemVariant> {
        return Slot(slot)
    }

    override fun insert(resource: ItemVariant, maxAmount: Long, transaction: TransactionContext): Long {
        return moveThroughSlots(maxAmount) { slot, amount -> slot.insert(resource, amount, transaction) }
    }

    override fun extract(resource: ItemVariant, maxAmount: Long, transaction: TransactionContext): Long {
        return moveThroughSlots(maxAmount) { slot, amount -> slot.extract(resource, amount, transaction) }
    }

    private inline fun moveThroughSlots(maxAmount: Long, move: (SingleSlotStorage<ItemVariant>, Long) -> Long): Long {
        var left = maxAmount

        for (slot in 0 until handler.slots) {
            if (left <= 0L)
                break

            left -= move(getSlot(slot), left)
        }

        return maxAmount - left
    }

    /** Puts in (above zero) or takes out (below zero) as much of [change] as the handler would. */
    private fun promise(slot: Int, resource: ItemVariant, change: Int, transaction: TransactionContext): Int {
        if (resource.isBlank || change == 0)
            return 0

        val promise = promised[slot]
        val before = promise?.amount?.toInt() ?: 0

        // The slot changes hands in this transaction, and the handler cannot be asked about the item to come yet.
        if (before != 0 && promise?.resource != resource)
            return 0

        var moved = move(slot, resource, before + change, true) - before

        if (moved > 0 && change > 0 && !fitsInSlot(slot, resource, before + moved, before + change)) {
            // The handler looks at more than this one slot (one big storage behind many slots, say). What it was
            // promised to get through the other slots takes up the same room.
            val elsewhere = promised.entries.sumOf { (other, it) -> if (other != slot && it.resource == resource && it.amount > 0L) it.amount.toInt() else 0 }

            if (elsewhere > 0)
                moved = move(slot, resource, before + elsewhere + change, true) - elsewhere - before
        }

        // A handler that only gives whole stacks, for one, may not be able to do just this much more or less.
        if (moved == 0 || (moved > 0) != (change > 0) || abs(moved) > abs(change))
            return 0

        updateSnapshots(transaction)
        promised = promised + (slot to ResourceAmount(resource, (before + moved).toLong()))

        return moved
    }

    private fun move(slot: Int, resource: ItemVariant, amount: Int, simulate: Boolean): Int {
        if (amount > 0) {
            val count = amount.coerceAtMost(getLimit(slot, resource))

            if (count > 0)
                return count - handler.insertItem(slot, resource.toStack(count), simulate).count.coerceIn(0, count)
        } else if (amount < 0 && resource.matches(handler.getStackInSlot(slot))) {
            val extracted = handler.extractItem(slot, -amount, simulate)

            if (resource.matches(extracted))
                return -extracted.count.coerceAtMost(-amount)
        }

        return 0
    }

    private fun getLimit(slot: Int, resource: ItemVariant): Int {
        val limit = handler.getSlotLimit(slot)
        // Only a slot that is made for more, like that of a drawer, may be given more than one stack at once.
        return if (limit > Item.ABSOLUTE_MAX_STACK_SIZE) limit else limit.coerceAtMost(resource.toStack().maxStackSize)
    }

    private fun fitsInSlot(slot: Int, resource: ItemVariant, amount: Int, maxAmount: Int): Boolean {
        val stack = handler.getStackInSlot(slot)

        if (!stack.isEmpty && !resource.matches(stack))
            return false

        return amount == maxAmount.coerceAtMost(getLimit(slot, resource) - stack.count)
    }

    override fun createSnapshot(): Map<Int, ResourceAmount<ItemVariant>> {
        return promised
    }

    override fun readSnapshot(snapshot: Map<Int, ResourceAmount<ItemVariant>>) {
        promised = snapshot
    }

    override fun onFinalCommit() {
        val promises = promised.entries.sortedBy { it.value.amount } // take out first, that makes room
        promised = emptyMap()

        Transfers.outsideOfTransaction {
            for ((slot, promise) in promises) {
                val amount = promise.amount.toInt()
                val left = amount - move(slot, promise.resource, amount, false)

                if (left > 0) {
                    // Too late to refuse it. Another slot may still have room.
                    val lost = ItemHandlerHelper.insertItem(handler, promise.resource.toStack(left), false)

                    if (!lost.isEmpty)
                        logger.warn("{} took fewer items than it had agreed to, {} got lost", handler, lost)
                }
            }
        }
    }

    override fun toString(): String {
        return "NeoForgeSlottedStorage[$handler]"
    }

    private inner class Slot(val slot: Int) : SingleSlotStorage<ItemVariant> {
        override fun insert(resource: ItemVariant, maxAmount: Long, transaction: TransactionContext): Long {
            return promise(slot, resource, maxAmount.toCount(), transaction).toLong()
        }

        override fun extract(resource: ItemVariant, maxAmount: Long, transaction: TransactionContext): Long {
            return -promise(slot, resource, -maxAmount.toCount(), transaction).toLong()
        }

        override fun isResourceBlank(): Boolean {
            return amount <= 0L
        }

        override fun getResource(): ItemVariant {
            if (isResourceBlank)
                return ItemVariant.blank()

            val stack = handler.getStackInSlot(slot)
            return if (stack.isEmpty) promised.getValue(slot).resource else ItemVariant.of(stack)
        }

        override fun getAmount(): Long {
            return handler.getStackInSlot(slot).count + (promised[slot]?.amount ?: 0L)
        }

        override fun getCapacity(): Long {
            return handler.getSlotLimit(slot).toLong()
        }

        private fun Long.toCount(): Int {
            return this.coerceIn(0L, Int.MAX_VALUE.toLong() / 2).toInt()
        }
    }

    companion object {
        private val logger = LoggerFactory.getLogger(NeoForgeSlottedStorage::class.java)

        // Whoever finds the same handler again in the middle of a transaction has to know what was promised already.
        private val storages: MutableMap<IItemHandler, NeoForgeSlottedStorage> = MapMaker().weakKeys().weakValues().makeMap()

        fun of(handler: IItemHandler): NeoForgeSlottedStorage {
            return storages.computeIfAbsent(handler, ::NeoForgeSlottedStorage)
        }
    }
}
