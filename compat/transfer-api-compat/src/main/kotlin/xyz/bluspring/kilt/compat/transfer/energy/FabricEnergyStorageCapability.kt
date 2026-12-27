// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.compat.transfer.energy

import io.github.fabricators_of_create.porting_lib.transfer.TransferUtil
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext
import net.neoforged.neoforge.energy.IEnergyStorage
import team.reborn.energy.api.EnergyStorage
import xyz.bluspring.kilt.compat.transfer.TransferInterop

open class FabricEnergyStorageCapability(val storage: EnergyStorage) : IEnergyStorage {
    override fun receiveEnergy(maxReceive: Int, simulate: Boolean): Int {
        return move(maxReceive, simulate, storage::insert)
    }

    override fun extractEnergy(maxExtract: Int, simulate: Boolean): Int {
        return move(maxExtract, simulate, storage::extract)
    }

    private inline fun move(maxAmount: Int, simulate: Boolean, move: (Long, TransactionContext) -> Long): Int {
        val amount = maxAmount.toLong() / TransferInterop.REBORN_ENERGY_TO_FORGE_ENERGY

        if (amount <= 0L)
            return 0

        TransferUtil.getTransaction().use { transaction ->
            val moved = move(amount, transaction)

            if (!simulate)
                transaction.commit()

            return moved.toForgeEnergy()
        }
    }

    override fun getEnergyStored(): Int {
        return storage.amount.toForgeEnergy()
    }

    override fun getMaxEnergyStored(): Int {
        return storage.capacity.toForgeEnergy()
    }

    override fun canExtract(): Boolean {
        return storage.supportsExtraction()
    }

    override fun canReceive(): Boolean {
        return storage.supportsInsertion()
    }

    // There are batteries on Fabric that hold more than NeoForge can count to.
    private fun Long.toForgeEnergy(): Int {
        return this.coerceIn(0L, Int.MAX_VALUE.toLong() / TransferInterop.REBORN_ENERGY_TO_FORGE_ENERGY).toInt() * TransferInterop.REBORN_ENERGY_TO_FORGE_ENERGY
    }
}
