// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.compat.transfer.item

import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant
import net.fabricmc.fabric.api.transfer.v1.storage.SlottedStorage
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView
import net.fabricmc.fabric.api.transfer.v1.storage.base.SingleSlotStorage
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext
import net.minecraft.world.item.ItemStack
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.items.ComponentItemHandler
import net.neoforged.neoforge.items.IItemHandler

/** A bag or the like of a NeoForge mod that keeps the items on its own stack ([ComponentItemHandler]), in a slot of Fabric. */
class NeoForgeSlottedItemStorage(context: ContainerItemContext, private val handler: IItemHandler) : SlottedStorage<ItemVariant> {
    private val item = object : NeoForgeContainerItem<IItemHandler>(context) {
        override fun find(stack: ItemStack): IItemHandler? = Capabilities.ItemHandler.ITEM.getCapability(stack, null)

        override fun getContents(handler: IItemHandler): Any {
            return List(handler.slots) { slot -> handler.getStackInSlot(slot).let { ItemVariant.of(it) to it.count } }
        }
    }

    @Suppress("UNCHECKED_CAST")
    override fun iterator(): MutableIterator<StorageView<ItemVariant>> {
        return slots.iterator() as MutableIterator<StorageView<ItemVariant>>
    }

    override fun getSlotCount(): Int {
        return item.peek()?.slots ?: 0
    }

    override fun getSlot(slot: Int): SingleSlotStorage<ItemVariant> {
        return Slot(slot)
    }

    override fun insert(resource: ItemVariant, maxAmount: Long, transaction: TransactionContext): Long {
        var left = maxAmount

        for (slot in 0 until slotCount) {
            if (left > 0L)
                left -= getSlot(slot).insert(resource, left, transaction)
        }

        return maxAmount - left
    }

    override fun extract(resource: ItemVariant, maxAmount: Long, transaction: TransactionContext): Long {
        var left = maxAmount

        for (slot in 0 until slotCount) {
            if (left > 0L)
                left -= getSlot(slot).extract(resource, left, transaction)
        }

        return maxAmount - left
    }

    private inner class Slot(private val slot: Int) : SingleSlotStorage<ItemVariant> {
        private val contents: ItemStack
            get() = item.peek()?.takeIf { slot < it.slots }?.getStackInSlot(slot) ?: ItemStack.EMPTY

        override fun insert(resource: ItemVariant, maxAmount: Long, transaction: TransactionContext): Long {
            if (resource.isBlank || maxAmount <= 0L)
                return 0L

            val count = maxAmount.coerceAtMost(resource.toStack().maxStackSize.toLong()).toInt()

            return item.move(transaction,
                { handler, simulate -> count - handler.insertItem(slot, resource.toStack(count), simulate).count },
                { handler, amount -> handler.extractItem(slot, amount, false) }
            )?.toLong() ?: NeoForgeSlottedStorage.of(handler).getSlot(slot).insert(resource, maxAmount, transaction)
        }

        override fun extract(resource: ItemVariant, maxAmount: Long, transaction: TransactionContext): Long {
            if (maxAmount <= 0L || contents.isEmpty || !resource.matches(contents))
                return 0L

            val count = maxAmount.coerceAtMost(resource.toStack().maxStackSize.toLong()).toInt()

            return item.move(transaction,
                { handler, simulate -> handler.extractItem(slot, count, simulate).count },
                { handler, amount -> handler.insertItem(slot, resource.toStack(amount), false) }
            )?.toLong() ?: NeoForgeSlottedStorage.of(handler).getSlot(slot).extract(resource, maxAmount, transaction)
        }

        override fun isResourceBlank(): Boolean {
            return contents.isEmpty
        }

        override fun getResource(): ItemVariant {
            return ItemVariant.of(contents)
        }

        override fun getAmount(): Long {
            return contents.count.toLong()
        }

        override fun getCapacity(): Long {
            return item.peek()?.takeIf { slot < it.slots }?.getSlotLimit(slot)?.toLong() ?: 0L
        }
    }
}
