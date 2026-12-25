// Written for Vilt, 25 December 2026.
package xyz.bluspring.kilt.compat.forge.mixin.quark;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.violetmoon.quark.content.tweaks.module.MagmaKeepsConcretePowderModule;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.ConcretePowderBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Lets Quark's module keep concrete powder a powder. Quark hooks the methods as NeoForge patches them, and here they still
 * have vanilla's parameters.
 */
@Mixin(ConcretePowderBlock.class)
public abstract class ConcretePowderBlockMixin {
    @ModifyReturnValue(method = "shouldSolidify", at = @At("RETURN"))
    private static boolean kilt$askQuarkBeforeSolidifying(boolean solidifies, BlockGetter level, BlockPos pos, BlockState state) {
        return solidifies && !MagmaKeepsConcretePowderModule.preventSolidify(level, pos, state);
    }

    @ModifyReturnValue(method = "touchesLiquid", at = @At("RETURN"))
    private static boolean kilt$askQuarkAboutLiquid(boolean touchesLiquid, BlockGetter level, BlockPos pos) {
        return touchesLiquid && !MagmaKeepsConcretePowderModule.preventSolidify(level, pos, level.getBlockState(pos));
    }
}
