// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.compat.transfer.energy

import com.google.common.collect.MapMaker
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext
import net.fabricmc.fabric.api.transfer.v1.transaction.base.SnapshotParticipant
import net.neoforged.neoforge.energy.IEnergyStorage
import team.reborn.energy.api.EnergyStorage
import xyz.bluspring.kilt.compat.transfer.TransferInterop
import xyz.bluspring.kilt.compat.transfer.Transfers
import kotlin.math.abs

class NeoForgeEnergyStorage private constructor(val storage: IEnergyStorage) : SnapshotParticipant<Int>(), EnergyStorage {
    /**
     * What the open transaction was promised, in Fabric's energy: above zero is still to be put in, below zero still to
     * be taken out. The storage does not know of it and answers as if nothing had happened, so whoever asks it
     * something has to count this in.
     */
    private var promised = 0

    override fun insert(maxAmount: Long, transaction: TransactionContext): Long {
        return promise(maxAmount.coerceIn(0L, MOST), transaction)
    }

    override fun extract(maxAmount: Long, transaction: TransactionContext): Long {
        return -promise(-maxAmount.coerceIn(0L, MOST), transaction)
    }

    /** Puts in (above zero) or takes out (below zero) as much of [change] as the storage would. */
    private fun promise(change: Long, transaction: TransactionContext): Long {
        var after = (promised + change).coerceIn(-MOST, MOST).toInt()
        var possible = move(after, true)

        // Only whole ones: Fabric's energy is the bigger unit, and it could not be told about a part of one.
        if (possible % TransferInterop.REBORN_ENERGY_TO_FORGE_ENERGY != 0) {
            after = possible / TransferInterop.REBORN_ENERGY_TO_FORGE_ENERGY
            possible = move(after, true)

            if (possible != after * TransferInterop.REBORN_ENERGY_TO_FORGE_ENERGY)
                return 0L
        }

        val moved = possible / TransferInterop.REBORN_ENERGY_TO_FORGE_ENERGY - promised

        if (moved == 0 || (moved > 0) != (change > 0L) || abs(moved) > abs(change))
            return 0L

        updateSnapshots(transaction)
        promised += moved

        return moved.toLong()
    }

    /** Takes an amount of Fabric's energy, answers with one of NeoForge's. */
    private fun move(amount: Int, simulate: Boolean): Int {
        val forgeAmount = amount * TransferInterop.REBORN_ENERGY_TO_FORGE_ENERGY

        return when {
            forgeAmount > 0 -> storage.receiveEnergy(forgeAmount, simulate).coerceIn(0, forgeAmount)
            forgeAmount < 0 -> -storage.extractEnergy(-forgeAmount, simulate).coerceIn(0, -forgeAmount)
            else -> 0
        }
    }

    override fun getAmount(): Long {
        return (storage.energyStored / TransferInterop.REBORN_ENERGY_TO_FORGE_ENERGY + promised).toLong()
    }

    override fun getCapacity(): Long {
        return storage.maxEnergyStored.toLong() / TransferInterop.REBORN_ENERGY_TO_FORGE_ENERGY
    }

    override fun supportsExtraction(): Boolean {
        return storage.canExtract()
    }

    override fun supportsInsertion(): Boolean {
        return storage.canReceive()
    }

    override fun createSnapshot(): Int {
        return promised
    }

    override fun readSnapshot(snapshot: Int) {
        promised = snapshot
    }

    override fun onFinalCommit() {
        val amount = promised
        promised = 0

        Transfers.outsideOfTransaction {
            move(amount, false)
        }
    }

    override fun toString(): String {
        return "NeoForgeEnergyStorage[$storage]"
    }

    companion object {
        /** The most of Fabric's energy that NeoForge can count. */
        private const val MOST = Int.MAX_VALUE.toLong() / TransferInterop.REBORN_ENERGY_TO_FORGE_ENERGY

        // Whoever finds the same storage again in the middle of a transaction has to know what was promised already.
        private val storages: MutableMap<IEnergyStorage, NeoForgeEnergyStorage> = MapMaker().weakKeys().weakValues().makeMap()

        fun of(storage: IEnergyStorage): NeoForgeEnergyStorage {
            return storages.computeIfAbsent(storage, ::NeoForgeEnergyStorage)
        }
    }
}
