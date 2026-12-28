// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.compat.fabric.mixin.architectury;

import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import dev.architectury.fluid.FluidStack;
import dev.architectury.hooks.fluid.FluidStackHooks;
import net.neoforged.neoforge.fluids.FluidType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import xyz.bluspring.kilt.helpers.mixin.CreateStatic;

/**
 * NeoForge mods ask here how much a bucket holds, in the units of NeoForge: see KiltFabricCompatsInsnConflictRemapProvider.
 */
@IfModLoaded("architectury")
@Pseudo
@Mixin({FluidStack.class, FluidStackHooks.class})
public abstract class FluidStackMixin {
    @Unique
    @CreateStatic
    private static long neoforge$bucketAmount() {
        return FluidType.BUCKET_VOLUME;
    }
}
