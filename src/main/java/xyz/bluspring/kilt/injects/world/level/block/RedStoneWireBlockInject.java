// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.world.level.block;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RedStoneWireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.extensions.IBlockExtension;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import xyz.bluspring.kilt.util.KiltHelper;

@Mixin(RedStoneWireBlock.class)
public abstract class RedStoneWireBlockInject extends Block {
    public RedStoneWireBlockInject(Properties properties) {
        super(properties);
    }

    @WrapOperation(method = "getConnectingSide(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;Z)Lnet/minecraft/world/level/block/state/properties/RedstoneSide;", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/RedStoneWireBlock;shouldConnectTo(Lnet/minecraft/world/level/block/state/BlockState;)Z", ordinal = 0))
    private boolean kilt$checkCanRedstoneConnect(BlockState state, Operation<Boolean> original, @Local(ordinal = 1) BlockPos pos, @Local(argsOnly = true) BlockGetter level) {
        return kilt$decidesItself(state) ? state.canRedstoneConnectTo(level, pos.above(), null) : original.call(state);
    }

   @WrapOperation(method = "getConnectingSide(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;Z)Lnet/minecraft/world/level/block/state/properties/RedstoneSide;", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/RedStoneWireBlock;shouldConnectTo(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/Direction;)Z", ordinal = 0))
    private boolean kilt$checkCanRedstoneConnect(BlockState state, Direction direction, Operation<Boolean> original, @Local(argsOnly = true) BlockGetter level, @Local(ordinal = 1) BlockPos pos) {
        return kilt$decidesItself(state) ? state.canRedstoneConnectTo(level, pos, direction) : original.call(state, direction);
    }

    @WrapOperation(method = "getConnectingSide(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;Z)Lnet/minecraft/world/level/block/state/properties/RedstoneSide;", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/RedStoneWireBlock;shouldConnectTo(Lnet/minecraft/world/level/block/state/BlockState;)Z", ordinal = 1))
    private boolean kilt$checkCanRedstoneConnectBelow(BlockState state, Operation<Boolean> original, @Local(ordinal = 1) BlockPos pos, @Local(argsOnly = true) BlockGetter level) {
        return kilt$decidesItself(state) ? state.canRedstoneConnectTo(level, pos.below(), null) : original.call(state);
    }

    @Unique
    private static boolean kilt$decidesItself(BlockState state) {
        return KiltHelper.INSTANCE.hasMethodOverride(state.getBlock().getClass(), IBlockExtension.class, "canConnectRedstone", BlockState.class, BlockGetter.class, BlockPos.class, Direction.class);
    }
}
