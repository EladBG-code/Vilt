// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.compat.transfer.fluid

import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant
import net.neoforged.neoforge.fluids.FluidStack

// "Nothing" is an empty stack in NeoForge, which mods pass around freely. Fabric's blank variant is not: a storage throws
// when it is asked to move that. So a blank variant has to be caught before it reaches one.

internal fun FluidStack.toVariant(): FluidVariant {
    return if (this.isEmpty) FluidVariant.blank() else FluidVariant.of(this.fluid, this.componentsPatch)
}

internal fun FluidVariant.toFluidStack(millibuckets: Int): FluidStack {
    return if (this.isBlank || millibuckets <= 0)
        FluidStack.EMPTY
    else
        FluidStack(this.fluid.builtInRegistryHolder(), millibuckets, this.components)
}
