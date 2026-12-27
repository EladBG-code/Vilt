// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;

@Mixin(Entity.class)
public interface EntityAccessor {
    @Invoker(value = "playMuffledStepSound", remap = false)
    void kilt$playMuffledStepSound(BlockState state, BlockPos pos);

    @Invoker(value = "playCombinationStepSounds", remap = false)
    void kilt$playCombinationStepSounds(BlockState primaryState, BlockState secondaryState, BlockPos primaryPos, BlockPos secondaryPos);
}
