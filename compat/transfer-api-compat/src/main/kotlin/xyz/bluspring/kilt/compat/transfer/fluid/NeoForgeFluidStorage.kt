// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.compat.transfer.fluid

import com.google.common.collect.MapMaker
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant
import net.fabricmc.fabric.api.transfer.v1.storage.Storage
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext
import net.fabricmc.fabric.api.transfer.v1.transaction.base.SnapshotParticipant
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.capability.IFluidHandler
import xyz.bluspring.kilt.compat.transfer.Transfers
import xyz.bluspring.kilt.util.neoforge.fluid.FluidTransferUtils.toDroplets
import xyz.bluspring.kilt.util.neoforge.fluid.FluidTransferUtils.toMillibuckets
import kotlin.math.abs

class NeoForgeFluidStorage private constructor(val handler: IFluidHandler) : SnapshotParticipant<Map<FluidVariant, Int>>(), Storage<FluidVariant> {
    /**
     * What the open transaction was promised, in millibuckets: above zero is still to be filled in, below zero still to
     * be drained. The handler does not know of it and answers as if nothing had happened, so whoever asks it something
     * has to count this in.
     */
    private var promised: Map<FluidVariant, Int> = emptyMap()

    override fun iterator(): MutableIterator<StorageView<FluidVariant>> {
        return MutableList<StorageView<FluidVariant>>(handler.tanks) { Tank(it) }.iterator()
    }

    override fun insert(resource: FluidVariant, maxAmount: Long, transaction: TransactionContext): Long {
        return promise(resource, maxAmount.toMillibuckets(), transaction).toDroplets()
    }

    override fun extract(resource: FluidVariant, maxAmount: Long, transaction: TransactionContext): Long {
        return -promise(resource, -maxAmount.toMillibuckets(), transaction).toDroplets()
    }

    /** Fills (above zero) or drains (below zero) as much of [change] as the handler would. */
    private fun promise(resource: FluidVariant, change: Int, transaction: TransactionContext): Int {
        if (resource.isBlank || change == 0)
            return 0

        val before = promised[resource] ?: 0
        val after = (before.toLong() + change).coerceIn(-Int.MAX_VALUE.toLong(), Int.MAX_VALUE.toLong()).toInt()
        val moved = move(resource, after, IFluidHandler.FluidAction.SIMULATE) - before

        // A handler that only moves whole buckets, for one, may not be able to do just this much more or less.
        if (moved == 0 || (moved > 0) != (change > 0) || abs(moved) > abs(change))
            return 0

        updateSnapshots(transaction)
        promised = promised + (resource to before + moved)

        return moved
    }

    private fun move(resource: FluidVariant, amount: Int, action: IFluidHandler.FluidAction): Int {
        if (amount > 0)
            return handler.fill(resource.toFluidStack(amount), action).coerceIn(0, amount)

        if (amount < 0) {
            val drained = handler.drain(resource.toFluidStack(-amount), action)

            if (drained.toVariant() == resource)
                return -drained.amount.coerceAtMost(-amount)
        }

        return 0
    }

    override fun createSnapshot(): Map<FluidVariant, Int> {
        return promised
    }

    override fun readSnapshot(snapshot: Map<FluidVariant, Int>) {
        promised = snapshot
    }

    override fun onFinalCommit() {
        val promises = promised.entries.sortedBy { it.value } // drain first, that makes room
        promised = emptyMap()

        Transfers.outsideOfTransaction {
            for ((resource, amount) in promises)
                move(resource, amount, IFluidHandler.FluidAction.EXECUTE)
        }
    }

    override fun toString(): String {
        return "NeoForgeFluidStorage[$handler]"
    }

    private inner class Tank(val tank: Int) : StorageView<FluidVariant> {
        private val contents: FluidStack
            get() {
                val stack = handler.getFluidInTank(tank)

                // With more than one tank there is no telling which of them it will be.
                if (promised.isEmpty() || handler.tanks != 1)
                    return stack

                val resource = if (stack.isEmpty) promised.keys.first() else stack.toVariant()
                return resource.toFluidStack(stack.amount + (promised[resource] ?: 0))
            }

        override fun extract(resource: FluidVariant, maxAmount: Long, transaction: TransactionContext): Long {
            val contents = this.contents

            if (contents.isEmpty || contents.toVariant() != resource)
                return 0L

            return this@NeoForgeFluidStorage.extract(resource, maxAmount.coerceAtMost(contents.amount.toDroplets()), transaction)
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
            return handler.getTankCapacity(tank).toDroplets()
        }
    }

    companion object {
        // Whoever finds the same handler again in the middle of a transaction has to know what was promised already.
        private val storages: MutableMap<IFluidHandler, NeoForgeFluidStorage> = MapMaker().weakKeys().weakValues().makeMap()

        fun of(handler: IFluidHandler): NeoForgeFluidStorage {
            return storages.computeIfAbsent(handler, ::NeoForgeFluidStorage)
        }
    }
}
