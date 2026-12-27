// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.compat.transfer.item

import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant
import net.fabricmc.fabric.api.transfer.v1.item.base.SingleStackStorage
import net.fabricmc.fabric.api.transfer.v1.storage.base.SingleSlotStorage
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext
import net.minecraft.core.component.PatchedDataComponentMap
import net.minecraft.world.item.ItemStack

/**
 * The stack that a mod of NeoForge asked about, for a storage of Fabric.
 *
 * Fabric never changes a stack, it swaps the item in its slot for another one. NeoForge goes on using the very stack it
 * asked about, so what the slot holds at the end of a transaction is written back into that one. Only for fluids can it
 * be told that the item has become another one (a bucket of water), see [container].
 */
class StackItemContext(private val original: ItemStack, private val mayBecomeAnother: Boolean) : ContainerItemContext {
    /** What has become of the item. This is the stack itself for as long as it is still the same item. */
    var container: ItemStack = original
        private set

    private val slot = object : SingleStackStorage() {
        override fun getStack(): ItemStack = container

        override fun setStack(stack: ItemStack) {
            container = stack
        }

        override fun canInsert(itemVariant: ItemVariant): Boolean {
            return mayBecomeAnother || itemVariant.isOf(original.item)
        }

        override fun onFinalCommit() {
            val result = container

            if (result === original || (mayBecomeAnother && !result.`is`(original.item)))
                return

            if (!result.isEmpty)
                (original.components as? PatchedDataComponentMap)?.restorePatch(result.componentsPatch)

            original.count = result.count
            container = original
        }
    }

    override fun getMainSlot(): SingleSlotStorage<ItemVariant> {
        return slot
    }

    override fun insertOverflow(itemVariant: ItemVariant, maxAmount: Long, transactionContext: TransactionContext): Long {
        return 0L // There is only the one stack.
    }

    override fun getAdditionalSlots(): List<SingleSlotStorage<ItemVariant>> {
        return emptyList()
    }
}
