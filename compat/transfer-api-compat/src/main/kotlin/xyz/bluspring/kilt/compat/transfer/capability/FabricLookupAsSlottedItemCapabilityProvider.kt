// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.compat.transfer.capability

import net.fabricmc.fabric.api.lookup.v1.item.ItemApiLookup
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant
import net.fabricmc.fabric.api.transfer.v1.storage.SlottedStorage
import net.fabricmc.fabric.api.transfer.v1.storage.Storage
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.neoforged.neoforge.capabilities.ICapabilityProvider
import xyz.bluspring.kilt.compat.transfer.FabricStorageWrapper

class FabricLookupAsSlottedItemCapabilityProvider<T, C>(
    val item: Item, val lookup: ItemApiLookup<Storage<ItemVariant>, C>,

    val context: (ItemStack) -> C,
    val isSelfStorage: (Storage<ItemVariant>) -> Boolean,
    val slottedCapability: (SlottedStorage<ItemVariant>, ItemStack) -> T,
) : ICapabilityProvider<ItemStack, Void?, T> {
    override fun getCapability(stack: ItemStack, context: Void?): T? {
        // Asked for every time: a mod of Fabric may name its provider after NeoForge has first asked about the item.
        val storage = this.lookup.getProvider(this.item)?.find(stack, this.context.invoke(stack))
            ?: return null

        // Ignore our own storage
        if (this.isSelfStorage.invoke(storage))
            return null

        // NeoForge's transfer API is effectively slot-based, so fallback to a wrapper for Fabric's transfer to be slotted.
        if (storage !is SlottedStorage<ItemVariant>)
            return this.slottedCapability.invoke(FabricStorageWrapper(storage), stack)

        return this.slottedCapability.invoke(storage, stack)
    }
}
