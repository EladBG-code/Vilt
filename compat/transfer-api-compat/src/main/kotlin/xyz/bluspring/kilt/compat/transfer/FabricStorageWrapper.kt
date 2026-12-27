// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.compat.transfer

import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant
import net.fabricmc.fabric.api.transfer.v1.storage.SlottedStorage
import net.fabricmc.fabric.api.transfer.v1.storage.Storage
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView
import net.fabricmc.fabric.api.transfer.v1.storage.base.SingleSlotStorage
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext
import net.minecraft.world.item.Item

/**
 * A storage of Fabric that has no slots, for NeoForge, which knows nothing else.
 *
 * Everything the storage holds is a slot to take from. What goes in is up to the storage as a whole, so there is one
 * more slot for that, which always looks empty.
 */
class FabricStorageWrapper(val wrapped: Storage<ItemVariant>) : SlottedStorage<ItemVariant> {
    override fun iterator(): MutableIterator<StorageView<ItemVariant>> {
        return wrapped.iterator()
    }

    override fun getSlotCount(): Int {
        return if (wrapped.supportsInsertion()) wrapped.count() + 1 else wrapped.count()
    }

    override fun getSlot(slot: Int): SingleSlotStorage<ItemVariant> {
        // The storage may have got shorter since the slots were counted.
        return wrapped.elementAtOrNull(slot)?.let(::OutputSlot) ?: InputSlot(slot == slotCount - 1)
    }

    override fun supportsInsertion(): Boolean {
        return wrapped.supportsInsertion()
    }

    override fun insert(resource: ItemVariant, maxAmount: Long, transaction: TransactionContext): Long {
        return wrapped.insert(resource, maxAmount, transaction)
    }

    override fun supportsExtraction(): Boolean {
        return wrapped.supportsExtraction()
    }

    override fun extract(resource: ItemVariant, maxAmount: Long, transaction: TransactionContext): Long {
        return wrapped.extract(resource, maxAmount, transaction)
    }

    override fun getVersion(): Long {
        return wrapped.version
    }

    private class OutputSlot(private val view: StorageView<ItemVariant>) : SingleSlotStorage<ItemVariant> {
        override fun insert(resource: ItemVariant, maxAmount: Long, transaction: TransactionContext): Long {
            return 0L
        }

        override fun extract(resource: ItemVariant, maxAmount: Long, transaction: TransactionContext): Long {
            return view.extract(resource, maxAmount, transaction)
        }

        override fun isResourceBlank(): Boolean {
            return view.isResourceBlank
        }

        override fun getResource(): ItemVariant {
            return view.resource
        }

        override fun getAmount(): Long {
            return view.amount
        }

        override fun getCapacity(): Long {
            return view.capacity
        }
    }

    private inner class InputSlot(private val isOpen: Boolean) : SingleSlotStorage<ItemVariant> {
        override fun insert(resource: ItemVariant, maxAmount: Long, transaction: TransactionContext): Long {
            return if (isOpen) wrapped.insert(resource, maxAmount, transaction) else 0L
        }

        override fun extract(resource: ItemVariant, maxAmount: Long, transaction: TransactionContext): Long {
            return 0L
        }

        override fun isResourceBlank(): Boolean {
            return true
        }

        override fun getResource(): ItemVariant {
            return ItemVariant.blank()
        }

        override fun getAmount(): Long {
            return 0L
        }

        override fun getCapacity(): Long {
            return Item.DEFAULT_MAX_STACK_SIZE.toLong()
        }
    }
}
