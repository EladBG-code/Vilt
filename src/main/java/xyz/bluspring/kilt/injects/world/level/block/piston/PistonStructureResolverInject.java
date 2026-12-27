// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.world.level.block.piston;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import xyz.bluspring.kilt.helpers.mixin.GameMethod;
import xyz.bluspring.kilt.helpers.mixin.OpenHandler;

@Mixin(PistonStructureResolver.class)
public abstract class PistonStructureResolverInject {
    @Shadow @Final private Level level;

    @ModifyReturnValue(method = "isSticky", at = @At("RETURN"))
    private static boolean kilt$checkIsSticky(boolean original, @Local(argsOnly = true) BlockState state) {
        return original || state.isStickyBlock();
    }

    @ModifyReturnValue(method = "canStickToEachOther", at = @At(value = "RETURN", ordinal = 2))
    private static boolean kilt$checkCanStickEachOther(boolean original, BlockState state1, BlockState state2) {
        if (state1.canStickTo(state2) && state2.canStickTo(state1))
            return true;

        // NeoForge's own answer is no for every block that isn't sticky for it, such as one that a Fabric mod made sticky
        return original && !state1.isStickyBlock() && !state2.isStickyBlock();
    }

    // NeoForge asks the blocks right here and has neither of Minecraft's two methods
    @WrapOperation(method = {"resolve", "addBlockLine"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/piston/PistonStructureResolver;isSticky(Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private boolean kilt$askIfSticky(BlockState state, Operation<Boolean> original) {
        if (!OpenHandler.isOpen())
            return original.call(state);

        return state.isStickyBlock() || GameMethod.isChanged() && original.call(state);
    }

    @WrapOperation(method = {"addBlockLine", "addBranchingBlocks"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/piston/PistonStructureResolver;canStickToEachOther(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private boolean kilt$askIfStickToEachOther(BlockState state1, BlockState state2, Operation<Boolean> original) {
        if (!OpenHandler.isOpen())
            return original.call(state1, state2);

        return state1.canStickTo(state2) && state2.canStickTo(state1)
            || !state1.isStickyBlock() && !state2.isStickyBlock() && original.call(state1, state2);
    }

    @ModifyExpressionValue(method = "addBlockLine", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;isAir()Z", ordinal = 0))
    private boolean kilt$checkIsEmptyBlock(boolean original, @Local(argsOnly = true) BlockPos pos) {
        return original || this.level.isEmptyBlock(pos);
    }
}
