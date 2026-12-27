// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.compat.transfer.capability

import net.fabricmc.fabric.api.lookup.v1.item.ItemApiLookup
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.neoforged.neoforge.capabilities.ICapabilityProvider

class FabricLookupAsItemCapabilityProvider<S, T, C, O : C>(
    val item: Item, val lookup: ItemApiLookup<S, C>,

    val context: (ItemStack) -> O,
    val isSelfStorage: (S) -> Boolean,
    val capability: (S, O) -> T,
) : ICapabilityProvider<ItemStack, Void?, T> {
    override fun getCapability(stack: ItemStack, context: Void?): T? {
        // Asked for every time: a mod of Fabric may name its provider after NeoForge has first asked about the item.
        val provider = this.lookup.getProvider(this.item)
            ?: return null

        val ctx = this.context.invoke(stack)
        val storage = provider.find(stack, ctx)
            ?: return null

        // Ignore our own storage
        if (this.isSelfStorage.invoke(storage))
            return null

        return this.capability.invoke(storage, ctx)
    }
}
