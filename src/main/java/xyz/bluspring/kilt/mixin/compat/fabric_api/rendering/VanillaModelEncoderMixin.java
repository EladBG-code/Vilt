// Changed for Vilt, 28 December 2026.
package xyz.bluspring.kilt.mixin.compat.fabric_api.rendering;

import java.util.function.Supplier;

import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.bluspring.kilt.helpers.FRAPIThreadedStorage;
import xyz.bluspring.kilt.injections.client.renderer.ItemBlockRenderTypesInjection;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

import net.fabricmc.fabric.api.renderer.v1.Renderer;
import net.fabricmc.fabric.api.renderer.v1.material.BlendMode;
import net.fabricmc.fabric.api.renderer.v1.material.RenderMaterial;
import net.fabricmc.fabric.api.renderer.v1.model.ModelHelper;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.fabricmc.fabric.impl.renderer.VanillaModelEncoder;

@Mixin(VanillaModelEncoder.class)
public class VanillaModelEncoderMixin {
    @Shadow(remap = false) @Final private static Renderer RENDERER;

    /**
     * A block that is drawn from the world itself and not into a section, as one that a piston moves, can have a model with data
     * or with layers of its own. Fabric's renderer would only ask it for its plain quads.
     *
     * <p>Every block of every section comes by here as well, so for those there is one question and nothing more.</p>
     */
    @Inject(method = "emitBlockQuads", at = @At("HEAD"), cancellable = true)
    private static void kilt$emitForgeQuads(BakedModel model, BlockState state, Supplier<RandomSource> randomSupplier, RenderContext context, CallbackInfo ci) {
        var level = FRAPIThreadedStorage.LEVEL.get();
        if (level == null)
            return;

        var pos = FRAPIThreadedStorage.POS.get();
        var modelDataManager = level.getModelDataManager();

        // apparently this occurs
        if (pos == null || modelDataManager == null)
            return;

        var modelData = model.getModelData(level, pos, state, modelDataManager.getAt(pos));
        var renderTypes = model.getRenderTypes(state, randomSupplier.get(), modelData);

        if (modelData == ModelData.EMPTY && (renderTypes.isEmpty() ||
            // TODO: this may cause performance issues, and might not actually be what we want, so.
            ChunkRenderTypeSet.intersection(ItemBlockRenderTypesInjection.getRenderLayers(state), renderTypes).asList().size() == renderTypes.asList().size())
        )
            return;

        var emitter = context.getEmitter();
        for (int i = 0; i <= ModelHelper.NULL_FACE_ID; i++) {
            var cullFace = ModelHelper.faceFromIndex(i);
            if (!context.hasTransform() && context.isFaceCulled(cullFace))
                continue;

            for (RenderType renderType : renderTypes) {
                var material = kilt$getMaterial(renderType);
                for (BakedQuad quad : model.getQuads(state, cullFace, randomSupplier.get(), modelData, renderType))
                    emitter.fromVanilla(quad, material, cullFace).emit();
            }
        }

        ci.cancel();
    }

    @Unique
    private static RenderMaterial kilt$getMaterial(RenderType renderType) {
        // TODO: figure out a way to check all other values
        return RENDERER.materialFinder()
            .blendMode(BlendMode.fromRenderLayer(renderType))
            .disableColorIndex(!renderType.format().getElementAttributeNames().contains("Color"))
            .disableDiffuse(!renderType.format().getElementAttributeNames().contains("UV0"))
            .find();
    }
}
