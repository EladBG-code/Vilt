// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.compat.transfer.capability

import net.fabricmc.fabric.api.lookup.v1.block.BlockApiLookup
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant
import net.fabricmc.fabric.api.transfer.v1.storage.SlottedStorage
import net.fabricmc.fabric.api.transfer.v1.storage.Storage
import net.minecraft.core.BlockPos
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.state.BlockState
import net.neoforged.neoforge.capabilities.IBlockCapabilityProvider
import xyz.bluspring.kilt.compat.transfer.FabricStorageWrapper

class FabricLookupAsSlottedBlockCapabilityProvider<T, C>(
    val block: Block, val lookup: BlockApiLookup<Storage<ItemVariant>, C>,

    val isSelfStorage: (Storage<ItemVariant>) -> Boolean,
    val slottedCapability: (SlottedStorage<ItemVariant>) -> T,
) : IBlockCapabilityProvider<T, C> {
    override fun getCapability(level: Level, pos: BlockPos, state: BlockState, blockEntity: BlockEntity?, context: C?): T? {
        // Asked for every time: a mod of Fabric may name its provider after NeoForge has first asked about the block.
        val storage = this.lookup.getProvider(this.block)?.find(level, pos, state, blockEntity, context)
            ?: return null

        // Ignore our own storage
        if (this.isSelfStorage.invoke(storage))
            return null

        // NeoForge's transfer API is effectively slot-based, so fallback to a wrapper for Fabric's transfer to be slotted.
        if (storage !is SlottedStorage<ItemVariant>)
            return this.slottedCapability.invoke(FabricStorageWrapper(storage))

        return this.slottedCapability.invoke(storage)
    }
}
