// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.world.level.block;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.ConcretePowderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.common.extensions.IBlockExtension;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import xyz.bluspring.kilt.helpers.mixin.GameMethod;
import xyz.bluspring.kilt.util.KiltHelper;

@Mixin(ConcretePowderBlock.class)
public abstract class ConcretePowderBlockInject {
    @Shadow
    private static boolean shouldSolidify(BlockGetter level, BlockPos pos, BlockState replaced) {
        throw new UnsupportedOperationException("Implemented via mixin");
    }

    @Shadow
    private static boolean touchesLiquid(BlockGetter level, BlockPos pos) {
        throw new UnsupportedOperationException("Implemented via mixin");
    }

    @Shadow
    private static boolean canSolidify(BlockState liquid) {
        throw new UnsupportedOperationException("Implemented via mixin");
    }

    @Unique private static final ThreadLocal<BlockState> kilt$currentPowder = new ThreadLocal<>();

    // NeoForge's versions also know which block falls or stands there, and ask it what makes it hard.
    private static boolean shouldSolidify(BlockGetter level, BlockPos pos, BlockState state, FluidState fluid) {
        return state.canBeHydrated(level, pos, fluid, pos) || touchesLiquid(level, pos, state);
    }

    private static boolean touchesLiquid(BlockGetter level, BlockPos pos, BlockState state) {
        if (GameMethod.isChanged()) {
            kilt$currentPowder.set(state);
            boolean result = touchesLiquid(level, pos);
            kilt$currentPowder.remove();
            return result;
        }

        BlockPos.MutableBlockPos next = pos.mutable();
        for (Direction direction : Direction.values()) {
            BlockState neighbor = level.getBlockState(next);
            if (direction != Direction.DOWN || state.canBeHydrated(level, pos, neighbor.getFluidState(), next) || kilt$isWaterOfFabricMod(state, neighbor)) {
                next.setWithOffset(pos, direction);
                neighbor = level.getBlockState(next);
                if ((state.canBeHydrated(level, pos, neighbor.getFluidState(), next) || kilt$isWaterOfFabricMod(state, neighbor)) && !neighbor.isFaceSturdy(level, pos, direction.getOpposite()))
                    return true;
            }
        }

        return false;
    }

    /** What a Fabric mod puts in the tag of water makes concrete hard, unless the powder is of a NeoForge mod that decides for itself. */
    @Unique
    private static boolean kilt$isWaterOfFabricMod(BlockState powder, BlockState liquid) {
        return canSolidify(liquid) && !KiltHelper.INSTANCE.hasMethodOverride(powder.getBlock().getClass(), IBlockExtension.class, "canBeHydrated", BlockState.class, BlockGetter.class, BlockPos.class, FluidState.class, BlockPos.class);
    }

    @WrapOperation(method = "onLand", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/ConcretePowderBlock;shouldSolidify(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private boolean kilt$askFallingBlock(BlockGetter level, BlockPos pos, BlockState replaced, Operation<Boolean> original, @Local(argsOnly = true, ordinal = 0) BlockState state) {
        if (GameMethod.isChanged()) {
            kilt$currentPowder.set(state);
            boolean result = shouldSolidify(level, pos, replaced);
            kilt$currentPowder.remove();
            return result;
        }

        return shouldSolidify(level, pos, state, replaced.getFluidState()) || kilt$isWaterOfFabricMod(state, replaced);
    }

    @WrapOperation(method = "getStateForPlacement", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/ConcretePowderBlock;shouldSolidify(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private boolean kilt$askWhenPlaced(BlockGetter level, BlockPos pos, BlockState replaced, Operation<Boolean> original) {
        if (GameMethod.isChanged())
            return shouldSolidify(level, pos, replaced);

        return shouldSolidify(level, pos, replaced, level.getFluidState(pos));
    }

    @WrapOperation(method = "updateShape", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/ConcretePowderBlock;touchesLiquid(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)Z"))
    private boolean kilt$askStandingBlock(BlockGetter level, BlockPos pos, Operation<Boolean> original, @Local(argsOnly = true, ordinal = 0) BlockState state) {
        return touchesLiquid(level, pos, state);
    }

    // The same in Minecraft's own two methods, for when a Fabric mod changes them.
    @WrapOperation(method = "shouldSolidify", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/ConcretePowderBlock;canSolidify(Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private static boolean kilt$askFallingBlock(BlockState replaced, Operation<Boolean> original, @Local(argsOnly = true) BlockGetter level, @Local(argsOnly = true) BlockPos pos) {
        return kilt$askPowder(replaced, original, level, pos, pos);
    }

    @WrapOperation(method = "touchesLiquid", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/ConcretePowderBlock;canSolidify(Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private static boolean kilt$askStandingBlock(BlockState neighbor, Operation<Boolean> original, @Local(argsOnly = true) BlockGetter level, @Local(argsOnly = true) BlockPos pos, @Local BlockPos.MutableBlockPos next) {
        return kilt$askPowder(neighbor, original, level, pos, next);
    }

    @Unique
    private static boolean kilt$askPowder(BlockState liquid, Operation<Boolean> original, BlockGetter level, BlockPos pos, BlockPos liquidPos) {
        BlockState powder = kilt$currentPowder.get();
        if (powder == null)
            powder = level.getBlockState(pos);

        return powder.canBeHydrated(level, pos, liquid.getFluidState(), liquidPos) || (original.call(liquid) && kilt$isWaterOfFabricMod(powder, liquid));
    }
}
