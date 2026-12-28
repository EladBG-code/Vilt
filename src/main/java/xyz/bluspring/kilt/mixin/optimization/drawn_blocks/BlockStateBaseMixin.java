// Written for Vilt, 28 December 2026.
package xyz.bluspring.kilt.mixin.optimization.drawn_blocks;

import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import xyz.bluspring.kilt.injections.client.renderer.block.DrawnBlockStateInjection;

import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.level.block.state.BlockBehaviour;

@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class BlockStateBaseMixin implements DrawnBlockStateInjection {
    // The threads that build the sections all write the same one here, or none.
    @Unique @Nullable private BakedModel kilt$plainModel;

    @Override
    public @Nullable BakedModel kilt$getPlainModel() {
        return this.kilt$plainModel;
    }

    @Override
    public void kilt$setPlainModel(@Nullable BakedModel model) {
        this.kilt$plainModel = model;
    }
}
