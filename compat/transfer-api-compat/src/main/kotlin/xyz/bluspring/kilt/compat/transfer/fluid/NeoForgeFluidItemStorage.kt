// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.compat.transfer.fluid

import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant
import net.fabricmc.fabric.api.transfer.v1.storage.Storage
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext
import net.minecraft.world.item.ItemStack
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.capability.IFluidHandler
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem
import xyz.bluspring.kilt.compat.transfer.item.NeoForgeContainerItem
import xyz.bluspring.kilt.util.neoforge.fluid.FluidTransferUtils.toDroplets
import xyz.bluspring.kilt.util.neoforge.fluid.FluidTransferUtils.toMillibuckets

/** A bucket, a tank or the like of a NeoForge mod, in a slot of Fabric. */
class NeoForgeFluidItemStorage(context: ContainerItemContext, private val handler: IFluidHandlerItem) : Storage<FluidVariant> {
    private val item = object : NeoForgeContainerItem<IFluidHandlerItem>(context) {
        override fun find(stack: ItemStack): IFluidHandlerItem? = Capabilities.FluidHandler.ITEM.getCapability(stack, null)

        override fun getContents(handler: IFluidHandlerItem): Any {
            return List(handler.tanks) { tank -> handler.getFluidInTank(tank).let { it.toVariant() to it.amount } }
        }

        override fun getContainer(handler: IFluidHandlerItem, stack: ItemStack): ItemStack = handler.container
    }

    override fun insert(resource: FluidVariant, maxAmount: Long, transaction: TransactionContext): Long {
        val stack = resource.toFluidStack(maxAmount.toMillibuckets())

        if (stack.isEmpty)
            return 0L

        return item.move(transaction,
            { handler, simulate -> handler.fill(stack.copy(), getAction(simulate)) },
            { handler, amount -> handler.drain(stack.copyWithAmount(amount), IFluidHandler.FluidAction.EXECUTE) }
        )?.toDroplets() ?: NeoForgeFluidStorage.of(handler).insert(resource, maxAmount, transaction)
    }

    override fun extract(resource: FluidVariant, maxAmount: Long, transaction: TransactionContext): Long {
        val stack = resource.toFluidStack(maxAmount.toMillibuckets())

        if (stack.isEmpty)
            return 0L

        return item.move(transaction,
            { handler, simulate -> handler.drain(stack.copy(), getAction(simulate)).let { if (it.toVariant() == resource) it.amount else 0 } },
            { handler, amount -> handler.fill(stack.copyWithAmount(amount), IFluidHandler.FluidAction.EXECUTE) }
        )?.toDroplets() ?: NeoForgeFluidStorage.of(handler).extract(resource, maxAmount, transaction)
    }

    private fun getAction(simulate: Boolean): IFluidHandler.FluidAction {
        return if (simulate) IFluidHandler.FluidAction.SIMULATE else IFluidHandler.FluidAction.EXECUTE
    }

    override fun iterator(): MutableIterator<StorageView<FluidVariant>> {
        return MutableList<StorageView<FluidVariant>>(item.peek()?.tanks ?: 0) { Tank(it) }.iterator()
    }

    private inner class Tank(private val tank: Int) : StorageView<FluidVariant> {
        private val contents: FluidStack
            get() = item.peek()?.takeIf { tank < it.tanks }?.getFluidInTank(tank) ?: FluidStack.EMPTY

        override fun extract(resource: FluidVariant, maxAmount: Long, transaction: TransactionContext): Long {
            val contents = this.contents

            if (contents.isEmpty || contents.toVariant() != resource)
                return 0L

            return this@NeoForgeFluidItemStorage.extract(resource, maxAmount.coerceAtMost(contents.amount.toDroplets()), transaction)
        }

        override fun isResourceBlank(): Boolean {
            return contents.isEmpty
        }

        override fun getResource(): FluidVariant {
            return contents.toVariant()
        }

        override fun getAmount(): Long {
            return contents.amount.toDroplets()
        }

        override fun getCapacity(): Long {
            return item.peek()?.takeIf { tank < it.tanks }?.getTankCapacity(tank)?.toDroplets() ?: 0L
        }
    }
}
