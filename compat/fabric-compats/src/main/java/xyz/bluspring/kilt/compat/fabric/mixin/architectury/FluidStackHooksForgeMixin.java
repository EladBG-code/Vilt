// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.compat.fabric.mixin.architectury;

import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import dev.architectury.fluid.FluidStack;
import dev.architectury.utils.Amount;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * This class comes from the NeoForge build of Architectury, where its fluid stacks hold those of NeoForge. The ones that it gives out here
 * are those of the Fabric build, and they hold their own.
 */
@IfModLoaded("architectury")
@Pseudo
@Mixin(targets = "dev.architectury.hooks.fluid.forge.FluidStackHooksForge", remap = false)
public abstract class FluidStackHooksForgeMixin {
    @Inject(method = "fromForge", at = @At("HEAD"), cancellable = true)
    private static void kilt$fromNeoForge(net.neoforged.neoforge.fluids.FluidStack stack, CallbackInfoReturnable<FluidStack> cir) {
        cir.setReturnValue(FluidStack.create(stack.getFluid(), stack.getAmount(), stack.getComponentsPatch()));
    }

    @Inject(method = "toForge", at = @At("HEAD"), cancellable = true)
    private static void kilt$toNeoForge(FluidStack stack, CallbackInfoReturnable<net.neoforged.neoforge.fluids.FluidStack> cir) {
        cir.setReturnValue(new net.neoforged.neoforge.fluids.FluidStack(stack.getFluid().builtInRegistryHolder(), Amount.toInt(stack.getAmount()), stack.getPatch()));
    }
}
