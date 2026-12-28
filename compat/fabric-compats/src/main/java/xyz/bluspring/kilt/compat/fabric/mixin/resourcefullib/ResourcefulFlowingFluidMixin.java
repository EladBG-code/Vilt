// Written for Vilt, 28 December 2026.
package xyz.bluspring.kilt.compat.fabric.mixin.resourcefullib;

import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import com.teamresourceful.resourcefullib.common.fluid.ResourcefulFlowingFluid;
import com.teamresourceful.resourcefullib.common.fluid.data.FluidData;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.fluids.FluidType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import net.minecraft.world.level.material.FlowingFluid;

@IfModLoaded("resourcefullib")
@Pseudo
@Mixin(ResourcefulFlowingFluid.class)
public abstract class ResourcefulFlowingFluidMixin extends FlowingFluid {
    @Unique private FluidType kilt$typeForFabric;

    @Shadow(remap = false) public abstract FluidData getData();

    @Override
    public FluidType neo$getFluidType() {
        FluidType type = this.getData().data();

        if (type != null)
            return type;

        // A Fabric mod's fluid has none, and gets one as every other fluid from Fabric does.
        if (this.kilt$typeForFabric == null)
            this.kilt$typeForFabric = CommonHooks.getVanillaFluidType(this);

        return this.kilt$typeForFabric;
    }
}
