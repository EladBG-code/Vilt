// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.compat.transfer.energy

import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext
import net.minecraft.world.item.ItemStack
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.energy.IEnergyStorage
import team.reborn.energy.api.EnergyStorage
import xyz.bluspring.kilt.compat.transfer.TransferInterop
import xyz.bluspring.kilt.compat.transfer.item.NeoForgeContainerItem

/** A battery, a tool or the like of a NeoForge mod, in a slot of Fabric. */
class NeoForgeEnergyItemStorage(context: ContainerItemContext, private val storage: IEnergyStorage) : EnergyStorage {
    private val item = object : NeoForgeContainerItem<IEnergyStorage>(context) {
        override fun find(stack: ItemStack): IEnergyStorage? = Capabilities.EnergyStorage.ITEM.getCapability(stack, null)

        override fun getContents(handler: IEnergyStorage): Any = handler.energyStored
    }

    override fun insert(maxAmount: Long, transaction: TransactionContext): Long {
        return item.move(transaction,
            { handler, simulate -> moveWhole(maxAmount, simulate, handler::receiveEnergy) },
            { handler, amount -> handler.extractEnergy(amount, false) }
        )?.let { it.toLong() / TransferInterop.REBORN_ENERGY_TO_FORGE_ENERGY } ?: NeoForgeEnergyStorage.of(storage).insert(maxAmount, transaction)
    }

    override fun extract(maxAmount: Long, transaction: TransactionContext): Long {
        return item.move(transaction,
            { handler, simulate -> moveWhole(maxAmount, simulate, handler::extractEnergy) },
            { handler, amount -> handler.receiveEnergy(amount, false) }
        )?.let { it.toLong() / TransferInterop.REBORN_ENERGY_TO_FORGE_ENERGY } ?: NeoForgeEnergyStorage.of(storage).extract(maxAmount, transaction)
    }

    /** Fabric's energy is the bigger unit, and it could not be told about a part of one. */
    private inline fun moveWhole(maxAmount: Long, simulate: Boolean, move: (Int, Boolean) -> Int): Int {
        val most = Int.MAX_VALUE.toLong() / TransferInterop.REBORN_ENERGY_TO_FORGE_ENERGY
        var amount = maxAmount.coerceIn(0L, most).toInt() * TransferInterop.REBORN_ENERGY_TO_FORGE_ENERGY

        amount = move(amount, true).coerceIn(0, amount)
        amount -= amount % TransferInterop.REBORN_ENERGY_TO_FORGE_ENERGY

        if (amount <= 0 || move(amount, true) != amount)
            return 0

        return if (simulate) amount else move(amount, false)
    }

    override fun getAmount(): Long {
        return (item.peek()?.energyStored ?: 0).toLong() / TransferInterop.REBORN_ENERGY_TO_FORGE_ENERGY
    }

    override fun getCapacity(): Long {
        return (item.peek()?.maxEnergyStored ?: 0).toLong() / TransferInterop.REBORN_ENERGY_TO_FORGE_ENERGY
    }

    override fun supportsInsertion(): Boolean {
        return item.peek()?.canReceive() == true
    }

    override fun supportsExtraction(): Boolean {
        return item.peek()?.canExtract() == true
    }
}
