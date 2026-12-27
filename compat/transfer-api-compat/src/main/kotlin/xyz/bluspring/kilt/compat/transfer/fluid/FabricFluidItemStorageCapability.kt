// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.compat.transfer.fluid

import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant
import net.fabricmc.fabric.api.transfer.v1.storage.Storage
import net.minecraft.world.item.ItemStack
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem
import xyz.bluspring.kilt.compat.transfer.item.StackItemContext

class FabricFluidItemStorageCapability(storage: Storage<FluidVariant>, val context: StackItemContext) : FabricFluidStorageCapability(storage), IFluidHandlerItem {
    override fun getContainer(): ItemStack {
        return context.container
    }
}
