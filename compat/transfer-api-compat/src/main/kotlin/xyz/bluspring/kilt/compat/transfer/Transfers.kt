// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.compat.transfer

import net.fabricmc.fabric.impl.transfer.transaction.TransactionManagerImpl

/**
 * Fabric moves things inside a transaction that can still be taken back as a whole. NeoForge knows no transactions: it
 * either asks what would happen, or it does it. The classes of this bridge ask during a transaction, keep what was
 * promised, and do it once the transaction is over.
 */
internal object Transfers {
    /**
     * Runs what a mod of NeoForge does at the end of a transaction.
     *
     * Fabric calls back while the transaction is still closing, and nobody may open another one then. The mod knows
     * nothing of that, and a pipe, for one, hands on what it gets right away, maybe to a storage of Fabric. That one
     * needs a transaction of its own, so the closing one is put aside for as long as it takes.
     */
    inline fun outsideOfTransaction(action: () -> Unit) {
        val closing = TransactionManagerImpl.MANAGERS.get()
        TransactionManagerImpl.MANAGERS.set(TransactionManagerImpl())

        try {
            action()
        } finally {
            TransactionManagerImpl.MANAGERS.set(closing)
        }
    }
}
