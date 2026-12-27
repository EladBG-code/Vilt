// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.compat.transfer.fluid

import io.github.fabricators_of_create.porting_lib.transfer.TransferUtil
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant
import net.fabricmc.fabric.api.transfer.v1.storage.Storage
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.capability.IFluidHandler
import xyz.bluspring.kilt.util.neoforge.fluid.FluidTransferUtils.toDroplets
import xyz.bluspring.kilt.util.neoforge.fluid.FluidTransferUtils.toMillibuckets

open class FabricFluidStorageCapability(val storage: Storage<FluidVariant>) : IFluidHandler {
    override fun getTanks(): Int {
        return storage.count()
    }

    override fun getFluidInTank(tank: Int): FluidStack {
        val view = storage.elementAtOrNull(tank) ?: return FluidStack.EMPTY
        return view.resource.toFluidStack(view.amount.toMillibuckets())
    }

    override fun getTankCapacity(tank: Int): Int {
        return storage.elementAtOrNull(tank)?.capacity?.toMillibuckets() ?: 0
    }

    override fun isFluidValid(tank: Int, stack: FluidStack): Boolean {
        if (stack.isEmpty || !storage.supportsInsertion())
            return false

        val view = storage.elementAtOrNull(tank) ?: return false
        val variant = stack.toVariant()

        // What is in there already is right, even when no more of it fits.
        if (view.resource == variant)
            return true

        TransferUtil.getTransaction().use { transaction ->
            return storage.insert(variant, FluidConstants.BUCKET, transaction) > 0L
        }
    }

    override fun fill(resource: FluidStack, action: IFluidHandler.FluidAction): Int {
        if (resource.isEmpty || !storage.supportsInsertion())
            return 0

        val variant = resource.toVariant()
        return moveWhole(resource.amount, action) { amount, transaction -> storage.insert(variant, amount, transaction) }
    }

    override fun drain(resource: FluidStack, action: IFluidHandler.FluidAction): FluidStack {
        if (resource.isEmpty || !storage.supportsExtraction())
            return FluidStack.EMPTY

        return drain(resource.toVariant(), resource.amount, action)
    }

    override fun drain(maxDrain: Int, action: IFluidHandler.FluidAction): FluidStack {
        if (maxDrain <= 0 || !storage.supportsExtraction())
            return FluidStack.EMPTY

        // The first fluid that comes out. A tank that gives nothing must not hide the ones behind it.
        for (variant in storage.nonEmptyViews().mapTo(LinkedHashSet()) { it.resource }) {
            val drained = drain(variant, maxDrain, action)

            if (!drained.isEmpty)
                return drained
        }

        return FluidStack.EMPTY
    }

    private fun drain(variant: FluidVariant, maxDrain: Int, action: IFluidHandler.FluidAction): FluidStack {
        return variant.toFluidStack(moveWhole(maxDrain, action) { amount, transaction -> storage.extract(variant, amount, transaction) })
    }

    /**
     * Moves whole millibuckets only. Fabric counts in 81sts of one, and a bottle, for one, is not a whole number of
     * millibuckets. NeoForge could not be told about the rest, which would then be lost or come out of nowhere.
     */
    private inline fun moveWhole(maxAmount: Int, action: IFluidHandler.FluidAction, move: (Long, TransactionContext) -> Long): Int {
        TransferUtil.getTransaction().use { transaction ->
            var amount = maxAmount

            // The second time is for a storage that stopped in the middle of a millibucket.
            repeat(2) {
                transaction.openNested().use { attempt ->
                    val moved = move(amount.toDroplets(), attempt)
                    amount = moved.toMillibuckets()

                    if (amount.toDroplets() == moved) {
                        attempt.commit()

                        if (action.execute())
                            transaction.commit()

                        return amount
                    }
                }
            }
        }

        return 0
    }
}
