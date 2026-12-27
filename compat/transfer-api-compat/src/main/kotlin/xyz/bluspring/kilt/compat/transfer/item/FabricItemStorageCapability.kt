// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.compat.transfer.item

import io.github.fabricators_of_create.porting_lib.transfer.TransferUtil
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant
import net.fabricmc.fabric.api.transfer.v1.storage.SlottedStorage
import net.minecraft.world.item.ItemStack
import net.neoforged.neoforge.items.IItemHandler

class FabricItemStorageCapability(val storage: SlottedStorage<ItemVariant>) : IItemHandler {
    override fun getSlots(): Int {
        return storage.slotCount
    }

    override fun getStackInSlot(slot: Int): ItemStack {
        val item = storage.getSlot(slot)

        if (item.isResourceBlank)
            return ItemStack.EMPTY

        return item.resource.toStack(TransferUtil.truncateLong(item.amount))
    }

    override fun insertItem(slot: Int, stack: ItemStack, simulate: Boolean): ItemStack {
        // Fabric throws when it is asked to move nothing, NeoForge does it all the time.
        if (stack.isEmpty)
            return ItemStack.EMPTY

        val item = storage.getSlot(slot)
        val variant = ItemVariant.of(stack)
        var left = stack.count.toLong()

        TransferUtil.getTransaction().use { transaction ->
            // Not every slot takes all that fits at once. An empty one of a shulker box item, in Fabric's own storage for
            // those, thinks at first that it has room for a single item.
            while (left > 0L) {
                val inserted = item.insert(variant, left, transaction)

                if (inserted <= 0L)
                    break

                left -= inserted
            }

            if (!simulate)
                transaction.commit()
        }

        return stack.copyWithCount(left.toInt())
    }

    override fun extractItem(slot: Int, amount: Int, simulate: Boolean): ItemStack {
        val item = storage.getSlot(slot)
        // This has to be known beforehand, the slot may be empty afterwards.
        val variant = item.resource

        if (variant.isBlank || amount <= 0)
            return ItemStack.EMPTY

        TransferUtil.getTransaction().use { transaction ->
            val extracted = item.extract(variant, amount.coerceAtMost(variant.toStack().maxStackSize).toLong(), transaction)

            if (!simulate)
                transaction.commit()

            return variant.toStack(extracted.toInt())
        }
    }

    override fun getSlotLimit(slot: Int): Int {
        return TransferUtil.truncateLong(storage.getSlot(slot).capacity)
    }

    override fun isItemValid(slot: Int, stack: ItemStack): Boolean {
        if (stack.isEmpty || !storage.supportsInsertion())
            return false

        // What is in the slot right now must not count, and there is no telling what an occupied one would take otherwise.
        val item = storage.getSlot(slot)
        return !item.isResourceBlank || !ItemStack.matches(insertItem(slot, stack, true), stack)
    }
}
