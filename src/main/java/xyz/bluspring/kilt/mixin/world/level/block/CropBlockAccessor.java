// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.mixin.world.level.block;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;

@Mixin(CropBlock.class)
public interface CropBlockAccessor {
    /** NeoForge's version, which knows the whole state of the plant. */
    @Invoker(value = "getGrowthSpeed", remap = false)
    static float kilt$getGrowthSpeed(BlockState state, BlockGetter level, BlockPos pos) {
        throw new UnsupportedOperationException("Implemented via mixin");
    }
}
