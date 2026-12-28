// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.world.level;

import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import xyz.bluspring.kilt.injections.world.level.LevelInjection;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * NeoForge splits the second half of {@link Level#setBlock(BlockPos, BlockState, int, int)} off into a method of its own,
 * which its mods call and change. It is not in {@link LevelInject} because that one is applied after the mixins of mods,
 * and they can only change what was added before them.
 */
@Mixin(Level.class)
public abstract class LevelBlockUpdateInject implements LevelAccessor, LevelInjection {
    @Shadow @Final public boolean isClientSide;

    @Shadow public abstract void setBlocksDirty(BlockPos pos, BlockState oldState, BlockState newState);
    @Shadow public abstract void sendBlockUpdated(BlockPos pos, BlockState oldState, BlockState newState, int flags);
    @Shadow public abstract void updateNeighbourForOutputSignal(BlockPos pos, Block block);
    @Shadow public abstract void onBlockStateChange(BlockPos pos, BlockState oldState, BlockState newState);

    // setBlock keeps its own copy of this, Fabric mods change it there.
    @Override
    public void markAndNotifyBlock(BlockPos pos, @Nullable LevelChunk chunk, BlockState oldState, BlockState newState, int flags, int recursionLeft) {
        Block block = newState.getBlock();
        BlockState currentState = this.getBlockState(pos);

        if (currentState == newState) {
            if (oldState != currentState) {
                this.setBlocksDirty(pos, oldState, currentState);
            }

            if ((flags & Block.UPDATE_CLIENTS) != 0
                && (!this.isClientSide || (flags & Block.UPDATE_INVISIBLE) == 0)
                && (this.isClientSide || chunk.getFullStatus() != null && chunk.getFullStatus().isOrAfter(FullChunkStatus.BLOCK_TICKING))) {
                this.sendBlockUpdated(pos, oldState, newState, flags);
            }

            if ((flags & Block.UPDATE_NEIGHBORS) != 0) {
                this.blockUpdated(pos, oldState.getBlock());

                if (!this.isClientSide && newState.hasAnalogOutputSignal()) {
                    this.updateNeighbourForOutputSignal(pos, block);
                }
            }

            if ((flags & Block.UPDATE_KNOWN_SHAPE) == 0 && recursionLeft > 0) {
                int neighbourFlags = flags & ~(Block.UPDATE_NEIGHBORS | Block.UPDATE_SUPPRESS_DROPS);
                oldState.updateIndirectNeighbourShapes(this, pos, neighbourFlags, recursionLeft - 1);
                newState.updateNeighbourShapes(this, pos, neighbourFlags, recursionLeft - 1);
                newState.updateIndirectNeighbourShapes(this, pos, neighbourFlags, recursionLeft - 1);
            }

            this.onBlockStateChange(pos, oldState, currentState);
            newState.onBlockStateChange((Level) (Object) this, pos, oldState);
        }
    }
}
