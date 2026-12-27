// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.world.level.block;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Cancellable;
import com.llamalad7.mixinextras.sugar.Local;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.PointedDripstoneBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

@Mixin(PointedDripstoneBlock.class)
public abstract class PointedDripstoneBlockInject extends Block {
    public PointedDripstoneBlockInject(Properties properties) {
        super(properties);
    }

    @Shadow
    private static boolean isStalactiteStartPos(BlockState state, LevelReader level, BlockPos pos) {
        return false;
    }

    @Shadow
    @Nullable
    private static BlockPos findTip(BlockState state, LevelAccessor level, BlockPos pos, int maxIterations, boolean isTipMerge) {
        return null;
    }

    @Shadow
    @Nullable
    private static BlockPos findFillableCauldronBelowStalactiteTip(Level level, BlockPos pos, Fluid fluid) {
        return null;
    }

    // Kilt: NeoForge takes the checks for water and lava out of this method, so that the fluids of mods can drip too.
    //       Other mods change the same few lines, and an injector that no longer finds them stops the game. So the
    //       method itself stays as it is, for water and lava, and what NeoForge adds stands beside it.
    @WrapMethod(method = "maybeTransferFluid")
    private static void kilt$dripFluidsOfMods(BlockState state, ServerLevel level, BlockPos pos, float randChance, Operation<Void> original) {
        if (isStalactiteStartPos(state, level, pos)) {
            var fluid = PointedDripstoneBlock.getCauldronFillFluidType(level, pos);
            var dripInfo = fluid.neo$getFluidType().getDripInfo();

            if (dripInfo != null && fluid != Fluids.WATER && fluid != Fluids.LAVA) {
                if (randChance < dripInfo.chance())
                    kilt$dripIntoCauldron(state, level, pos, fluid);

                return;
            }
        }

        original.call(state, level, pos, randChance);
    }

    @Unique
    private static void kilt$dripIntoCauldron(BlockState state, ServerLevel level, BlockPos pos, Fluid fluid) {
        var tip = findTip(state, level, pos, 11, false);
        if (tip == null)
            return;

        var cauldron = findFillableCauldronBelowStalactiteTip(level, tip, fluid);
        if (cauldron == null)
            return;

        // The drop falls for as long as it does in vanilla.
        level.levelEvent(LevelEvent.DRIPSTONE_DRIP, tip, 0);
        level.scheduleTick(cauldron, level.getBlockState(cauldron).getBlock(), 50 + tip.getY() - cauldron.getY());
    }

    @ModifyVariable(method = "spawnDripParticle(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/material/Fluid;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;addParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)V"))
    private static ParticleOptions kilt$tryHandleCustomParticle(ParticleOptions options, @Cancellable CallbackInfo ci, @Local(ordinal = 1) Fluid fluid) {
        var dripInfo = fluid.neo$getFluidType().getDripInfo();
        if (dripInfo != null) {
            var particle = dripInfo.dripParticle();

            if (particle == null) {
                ci.cancel();
            }

            return particle;
        }

        return options;
    }

    @ModifyReturnValue(method = "canFillCauldron", at = @At("RETURN"))
    private static boolean kilt$checkHasDripInfo(boolean original, @Local(argsOnly = true) Fluid fluid) {
        return original || fluid.neo$getFluidType().getDripInfo() != null;
    }
}
