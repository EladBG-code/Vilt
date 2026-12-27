// Changed for Vilt, 28 December 2026.
package xyz.bluspring.kilt.injects.world.level.pathfinder;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.CollisionGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import xyz.bluspring.kilt.injections.world.level.pathfinder.PathfindingContextInjection;

@Mixin(PathfindingContext.class)
public class PathfindingContextInject implements PathfindingContextInjection {
    @Shadow
    @Final
    private BlockPos.MutableBlockPos mutablePos;

    @Shadow
    @Final
    private CollisionGetter level;

    // Kilt: Fabric API looks at the block each time the context is asked about a position, so there is no need to look at
    //       it once more right after that.
    @Unique private BlockState kilt$lastState;
    @Unique private int kilt$lastX;
    @Unique private int kilt$lastY;
    @Unique private int kilt$lastZ;

    @ModifyReturnValue(method = "getBlockState", at = @At("RETURN"))
    private BlockState kilt$rememberState(BlockState state, @Local(argsOnly = true) BlockPos pos) {
        if (pos == this.mutablePos) {
            this.kilt$lastState = state;
            this.kilt$lastX = pos.getX();
            this.kilt$lastY = pos.getY();
            this.kilt$lastZ = pos.getZ();
        }

        return state;
    }

    @Unique private @Nullable PathType kilt$adjacentPathType;

    @Override
    public @Nullable PathType kilt$takeAdjacentPathType() {
        PathType pathType = this.kilt$adjacentPathType;
        this.kilt$adjacentPathType = null;
        return pathType;
    }

    @Override
    public void kilt$setAdjacentPathType(PathType pathType) {
        this.kilt$adjacentPathType = pathType;
    }

    @Override
    public BlockPos currentEvalPos() {
        return this.mutablePos;
    }

    @Override
    public BlockState kilt$getCurrentEvalState() {
        BlockPos pos = this.mutablePos;

        if (this.kilt$lastState != null && this.kilt$lastX == pos.getX() && this.kilt$lastY == pos.getY() && this.kilt$lastZ == pos.getZ()) {
            return this.kilt$lastState;
        }

        return this.level.getBlockState(pos);
    }
}
