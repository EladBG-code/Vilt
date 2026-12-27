// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.compat.create.mixin.flywheel;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import dev.engine_room.flywheel.lib.model.SimpleModel;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.extensions.IBakedModelExtension;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.common.extensions.IBlockExtension;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.bluspring.kilt.injections.client.renderer.ItemBlockRenderTypesInjection;
import xyz.bluspring.kilt.util.KiltHelper;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

@IfModLoaded("flywheel")
@Pseudo
@Mixin(targets = "dev.engine_room.flywheel.lib.model.baked.BakedModelBufferer")
public abstract class BakedModelBuffererMixin {
    @Inject(method = "bufferModel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/ItemBlockRenderTypes;getChunkRenderType(Lnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/client/renderer/RenderType;"))
    private static void kilt$flywheel$tryLoadModelDataSingle(CallbackInfoReturnable<SimpleModel> cir, @Local BlockPos pos, @Local BakedModel model, @Local(argsOnly = true) BlockAndTintGetter level, @Local BlockState state, @Local long seed, @Local RandomSource random,
                                                             @Share("modelData") LocalRef<ModelData> modelDataRef, @Share("renderTypes") LocalRef<ChunkRenderTypeSet> renderTypes) {
        ModelData modelData = level.getModelData(pos);
        random.setSeed(seed);

        if (model != null) {
            modelDataRef.set(model.getModelData(level, pos, state, modelData));
            renderTypes.set(model.getRenderTypes(state, random, modelData));
        } else {
            modelDataRef.set(modelData);
            renderTypes.set(ItemBlockRenderTypesInjection.getRenderLayers(state));
        }
    }

    @Inject(method = "bufferBlocks", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/ItemBlockRenderTypes;getChunkRenderType(Lnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/client/renderer/RenderType;"))
    private static void kilt$flywheel$tryLoadModelData(CallbackInfoReturnable<SimpleModel> cir, @Local BlockPos pos, @Local BakedModel model, @Local(argsOnly = true) BlockAndTintGetter level, @Local BlockState state, @Local long seed, @Local RandomSource random,
                                                       @Share("modelData") LocalRef<ModelData> modelData, @Share("renderTypes") LocalRef<ChunkRenderTypeSet> renderTypes) {
        modelData.set(model.getModelData(level, pos, state, level.getModelData(pos)));
        random.setSeed(seed);
        renderTypes.set(model.getRenderTypes(state, random, modelData.get()));
    }

    @WrapOperation(method = {"bufferBlocks", "bufferModel"}, at = @At(value = "INVOKE", target = "Ldev/engine_room/flywheel/lib/model/baked/FabricMeshEmitterManager;prepareForModel(Lnet/minecraft/client/resources/model/BakedModel;Lnet/minecraft/client/renderer/RenderType;ZZ)Lnet/minecraft/client/resources/model/BakedModel;"))
    private static BakedModel kilt$flywheel$prepareAllRenderTypes(@Coerce Object instance, BakedModel model, RenderType defaultLayer, boolean useAo, boolean defaultAo, Operation<BakedModel> original, @Share("models") LocalRef<Map<RenderType, Supplier<BakedModel>>> modelsRef, @Share("renderTypes") LocalRef<ChunkRenderTypeSet> renderTypes) {
        if (renderTypes.get().contains(defaultLayer) && renderTypes.get().asList().size() == 1) {
            return original.call(instance, model, defaultLayer, useAo, defaultAo);
        }

        modelsRef.set(new HashMap<>());
        for (RenderType renderType : renderTypes.get()) {
            modelsRef.get().put(renderType, () -> original.call(instance, model, renderType, useAo, defaultAo));
        }

        return model;
    }

    @WrapOperation(method = {"bufferBlocks", "bufferModel"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/block/ModelBlockRenderer;tesselateBlock(Lnet/minecraft/world/level/BlockAndTintGetter;Lnet/minecraft/client/resources/model/BakedModel;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;ZLnet/minecraft/util/RandomSource;JI)V"))
    private static void kilt$flywheel$tryAddModelDataToTesselate(ModelBlockRenderer instance, BlockAndTintGetter level, BakedModel model, BlockState state, BlockPos pos, PoseStack poseStack, VertexConsumer consumer, boolean checkSides, RandomSource random, long seed, int packedOverlay, Operation<Void> original, @Share("modelData") LocalRef<ModelData> modelData, @Share("models") LocalRef<Map<RenderType, Supplier<BakedModel>>> modelsRef) {
        if (modelsRef.get() == null) {
            original.call(instance, level, model, state, pos, poseStack, consumer, checkSides, random, seed, packedOverlay);
        } else {
            for (Map.Entry<RenderType, Supplier<BakedModel>> entry : modelsRef.get().entrySet()) {
                poseStack.pushPose();
                instance.tesselateBlock(level, entry.getValue().get(), state, pos, poseStack, consumer, checkSides, random, seed, packedOverlay, modelData.get(), entry.getKey());
                poseStack.popPose();
            }
        }
    }

    @WrapOperation(method = {"bufferModel", "bufferBlocks"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;getLightEmission()I"))
    private static int kilt$flywheel$tryCheckNeoLightEmission(BlockState instance, Operation<Integer> original, @Local(argsOnly = true) BlockAndTintGetter level, @Local BlockPos pos, @Local BakedModel model) {
        // A model that decides on its own shading also decides whether the light of its block matters: it's asked below.
        if (kilt$flywheel$decidesAmbientOcclusion(model)) {
            return 0;
        }

        if (KiltHelper.INSTANCE.hasMethodOverrideWithReturnType(instance.getBlock().getClass(), IBlockExtension.class, "getLightEmission", int.class, BlockState.class, BlockGetter.class, BlockPos.class)) {
            return instance.getLightEmission(level, pos);
        }

        return original.call(instance);
    }

    @WrapOperation(method = {"bufferModel", "bufferBlocks"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/resources/model/BakedModel;useAmbientOcclusion()Z"))
    private static boolean kilt$flywheel$tryCheckNeoAo(BakedModel instance, Operation<Boolean> original, @Local(argsOnly = true) BlockAndTintGetter level, @Local BlockPos pos, @Local BlockState state, @Local RenderType renderType, @Share("modelData") LocalRef<ModelData> modelData) {
        if (kilt$flywheel$decidesAmbientOcclusion(instance)) {
            return switch (instance.useAmbientOcclusion(state, modelData.get(), renderType)) {
                case TRUE -> true;
                case DEFAULT -> state.getLightEmission(level, pos) == 0;
                case FALSE -> false;
            };
        }

        return original.call(instance);
    }

    @Unique
    private static boolean kilt$flywheel$decidesAmbientOcclusion(BakedModel model) {
        return model != null && KiltHelper.INSTANCE.hasMethodOverride(model.getClass(), IBakedModelExtension.class, "useAmbientOcclusion", BlockState.class, ModelData.class, RenderType.class);
    }
}
