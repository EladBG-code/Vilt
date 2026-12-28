// TRACKED HASH: 8052166e9529780ad90ee8b00eda7d0ee8ffc2ca
// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.world.level.material;

import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.extensions.IFluidExtension;
import net.neoforged.neoforge.fluids.FluidType;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Implements;
import org.spongepowered.asm.mixin.Interface;
import org.spongepowered.asm.mixin.Intrinsic;
import org.spongepowered.asm.mixin.Mixin;
import xyz.bluspring.kilt.util.KiltHelper;
import xyz.bluspring.kilt.workarounds.FluidWorkaround;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.material.Fluid;

@Implements(@Interface(iface = FluidWorkaround.class, prefix = "kilt$i$"))
@Mixin(Fluid.class)
public abstract class FluidInject implements IFluidExtension, FluidWorkaround {
    private FluidType forgeFluidType;

    @NotNull
    @Override
    public FluidType neo$getFluidType() {
        // Kilt: Only set for a fluid that has no answer of its own.
        if (forgeFluidType != null)
            return forgeFluidType;

        // Kilt: We pray that this works
        if (KiltHelper.INSTANCE.hasMethodOverrideWithReturnType(this.getClass(), Fluid.class, "getFluidType", FluidType.class)) {
            return this.getFluidType();
        }

        forgeFluidType = CommonHooks.getVanillaFluidType((Fluid) (Object) this);
        return forgeFluidType;
    }

    /** Fluid stacks of mods print this. */
    @Override
    public String toString() {
        return BuiltInRegistries.FLUID.wrapAsHolder((Fluid) (Object) this).getRegisteredName();
    }

    @Intrinsic
    public FluidType kilt$i$getFluidType() {
        return this.neo$getFluidType();
    }
}
