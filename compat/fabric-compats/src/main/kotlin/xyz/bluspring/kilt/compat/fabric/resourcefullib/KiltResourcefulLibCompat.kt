// Changed for Vilt, 28 December 2026.
package xyz.bluspring.kilt.compat.fabric.resourcefullib

import com.teamresourceful.resourcefullib.common.fluid.ResourcefulFlowingFluid
import net.minecraft.world.level.material.FluidState
import net.neoforged.neoforge.fluids.FluidType
import net.neoforged.neoforge.registries.DeferredRegister
import xyz.bluspring.kilt.Kilt

object KiltResourcefulLibCompat {
    @JvmStatic
    fun <T> attachToModContainer(modId: String, register: DeferredRegister<T>) {
        val container = Kilt.loader.getMod(modId) ?: throw IllegalArgumentException("Could not find NeoForge mod by ID $modId!")
        register.register(container.eventBus)
    }

    /** True for the fluids of NeoForge mods. Resourceful Lib gives no fluid types to those of Fabric mods. */
    @JvmStatic
    fun hasFluidType(state: FluidState?): Boolean {
        val fluid = state?.type as? ResourcefulFlowingFluid ?: return false
        return fluid.data.data<FluidType?>() != null
    }
}
