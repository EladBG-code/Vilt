// Written for Vilt, 28 December 2026.
package xyz.bluspring.kilt.mixin.optimization.drawn_blocks;

import java.util.Map;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.bluspring.kilt.injections.client.renderer.block.DrawnBlockStateInjection;

import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

@Mixin(BlockModelShaper.class)
public abstract class BlockModelShaperMixin {
    /** With other resources come other models. A state that remembers one of the old ones would only keep it in memory. */
    @Inject(method = "replaceCache", at = @At("HEAD"))
    private void kilt$forgetOldModels(Map<BlockState, BakedModel> models, CallbackInfo ci) {
        for (BlockState state : Block.BLOCK_STATE_REGISTRY)
            ((DrawnBlockStateInjection) state).kilt$setPlainModel(null);
    }
}
