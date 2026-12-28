// Changed for Vilt, 28 December 2026.
package xyz.bluspring.kilt.injects.world.level.pathfinder;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import xyz.bluspring.kilt.injections.world.level.block.state.BlockBehaviourInjection.BlockStateBaseInjection;

@Mixin(WalkNodeEvaluator.class)
public abstract class WalkNodeEvaluatorInject {
    // Kilt: A mob looks at 24 neighbours for every step it thinks about, and nearly none of them has a word to say about it.
    @ModifyExpressionValue(method = "checkNeighbourBlocks", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/pathfinder/PathfindingContext;getPathTypeFromState(III)Lnet/minecraft/world/level/pathfinder/PathType;"))
    private static PathType kilt$tryGetAdjacentBlockPathType(PathType pathType, @Local(argsOnly = true) PathfindingContext context) {
        BlockState blockState = context.kilt$getCurrentEvalState();

        if (((BlockStateBaseInjection) blockState).kilt$canHaveAdjacentPathType()) {
            PathType adjacentPathType = kilt$askForAdjacentPathType(context, blockState, pathType);

            // This replaces vanilla, should probably add a check for kilt stuff or something
            if (adjacentPathType != null) {
                context.kilt$setAdjacentPathType(adjacentPathType);
                return PathType.DAMAGE_OTHER; // with this one the game looks no further, and what it returns is replaced below
            }
        }

        return pathType;
    }

    @ModifyReturnValue(method = "checkNeighbourBlocks", at = @At("RETURN"))
    private static PathType kilt$returnAdjacentBlockPathType(PathType pathType, @Local(argsOnly = true) PathfindingContext context) {
        PathType adjacentPathType = context.kilt$takeAdjacentPathType();

        return adjacentPathType != null ? adjacentPathType : pathType;
    }

    @Unique
    @Nullable
    private static PathType kilt$askForAdjacentPathType(PathfindingContext context, BlockState blockState, PathType pathType) {
        BlockPos currentEvalPos = context.currentEvalPos();
        PathType blockPathType = blockState.getAdjacentBlockPathType(context.level(), currentEvalPos, null, pathType);

        if (blockPathType != null) {
            return blockPathType;
        }

        return blockState.getFluidState().getAdjacentBlockPathType(context.level(), currentEvalPos, null, pathType);
    }

    // please tell me this crash no longer occurs...
    /*@Inject(method = "getBlockPathTypeRaw", at = @At(value = "INVOKE_ASSIGN", target = "Lnet/minecraft/world/level/BlockGetter;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;", shift = At.Shift.AFTER), cancellable = true)
    private static void kilt$tryGetBlockPathType(BlockGetter level, BlockPos pos, CallbackInfoReturnable<BlockPathTypes> cir, @Local BlockState state) {
        try {
            var type = state.getBlockPathType(level, pos, null);
            if (type != null)
                cir.setReturnValue(type);
        } catch (NullPointerException ignored) {} // Kilt: The Forge deferred registry is going to be the fucking death of me. (crash only triggers w/ Lithium)
    }

    @Inject(method = "getBlockPathTypeRaw", at = @At(value = "INVOKE_ASSIGN", target = "Lnet/minecraft/world/level/BlockGetter;getFluidState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/material/FluidState;", shift = At.Shift.AFTER), cancellable = true)
    private static void kilt$tryGetFluidBlockPathType(BlockGetter level, BlockPos pos, CallbackInfoReturnable<BlockPathTypes> cir, @Local FluidState state) {
        try {
            var type = state.getBlockPathType(level, pos, null, false);
            if (type != null)
                cir.setReturnValue(type);
        } catch (NullPointerException ignored) {} // Kilt: The Forge deferred registry is going to be the fucking death of me. (crash only triggers w/ Lithium)
    }

    @Inject(method = "getBlockPathTypeRaw", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/material/FluidState;is(Lnet/minecraft/tags/TagKey;)Z", ordinal = 1), cancellable = true)
    private static void kilt$tryGetLoggableFluidBlockPathType(BlockGetter level, BlockPos pos, CallbackInfoReturnable<BlockPathTypes> cir, @Local FluidState state) {
        try {
            var type = state.getBlockPathType(level, pos, null, true);
            if (type != null)
                cir.setReturnValue(type);
        } catch (NullPointerException ignored) {} // Kilt: The Forge deferred registry is going to be the fucking death of me. (crash only triggers w/ Lithium)
    }*/
}
