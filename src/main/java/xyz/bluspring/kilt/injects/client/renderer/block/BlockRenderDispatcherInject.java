// TRACKED HASH: 888fe9a96f9d5a8c2d781b57f5dd842300de67c8
// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.client.renderer.block;

import com.llamalad7.mixinextras.injector.ModifyReceiver;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.neoforged.neoforge.client.RenderTypeHelper;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.lighting.LightPipelineAwareModelBlockRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.bluspring.kilt.helpers.mixin.Forwarder;
import xyz.bluspring.kilt.injections.client.renderer.block.BlockRenderDispatcherInjection;
import xyz.bluspring.kilt.util.client.KiltClientHelper;

import net.minecraft.client.color.block.BlockColors;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.block.LiquidBlockRenderer;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;

@Mixin(BlockRenderDispatcher.class)
public abstract class BlockRenderDispatcherInject implements BlockRenderDispatcherInjection {
    @Shadow @Final @Mutable private ModelBlockRenderer modelRenderer;

    @Shadow public abstract void renderBreakingTexture(BlockState blockState, BlockPos blockPos, BlockAndTintGetter blockAndTintGetter, PoseStack poseStack, VertexConsumer vertexConsumer);
    @Shadow public abstract void renderSingleBlock(BlockState blockState, PoseStack poseStack, MultiBufferSource multiBufferSource, int i, int j);

    @Shadow public abstract void renderBatched(BlockState blockState, BlockPos blockPos, BlockAndTintGetter blockAndTintGetter, PoseStack poseStack, VertexConsumer vertexConsumer, boolean bl, RandomSource randomSource);

    @Shadow public abstract BakedModel getBlockModel(BlockState state);

    @Shadow
    @Final
    private LiquidBlockRenderer liquidBlockRenderer;

    @Inject(method = "<init>", at = @At("TAIL"))
    public void kilt$useForgeModelRenderer(BlockModelShaper blockModelShaper, BlockEntityWithoutLevelRenderer blockEntityWithoutLevelRenderer, BlockColors blockColors, CallbackInfo ci) {
        this.modelRenderer = new LightPipelineAwareModelBlockRenderer(blockColors);
    }

    @Unique private final ThreadLocal<ModelData> kilt$modelData = ThreadLocal.withInitial(() -> ModelData.EMPTY);
    @Unique private final ThreadLocal<RenderType> kilt$renderType = new ThreadLocal<>();

    @Override
    public void renderBreakingTexture(BlockState state, BlockPos pos, BlockAndTintGetter level, PoseStack poseStack, VertexConsumer consumer, ModelData data) {
        kilt$modelData.set(data);
        this.renderBreakingTexture(state, pos, level, poseStack, consumer);
        kilt$modelData.set(ModelData.EMPTY);
    }

    @Forwarder
    private void kilt$forwardRenderBreakingTexture(BlockState state, BlockPos pos, BlockAndTintGetter level, PoseStack poseStack, VertexConsumer consumer) {
        this.renderBreakingTexture(state, pos, level, poseStack, consumer, kilt$modelData.get());
    }

    @WrapOperation(method = "renderBreakingTexture", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/block/ModelBlockRenderer;tesselateBlock(Lnet/minecraft/world/level/BlockAndTintGetter;Lnet/minecraft/client/resources/model/BakedModel;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;ZLnet/minecraft/util/RandomSource;JI)V"))
    private void kilt$tryUseForgeTesselate(ModelBlockRenderer instance, BlockAndTintGetter blockAndTintGetter, BakedModel bakedModel, BlockState blockState, BlockPos blockPos, PoseStack poseStack, VertexConsumer vertexConsumer, boolean bl, RandomSource randomSource, long l, int i, Operation<Void> original) {
        ModelData modelData = bakedModel.getModelData(blockAndTintGetter, blockPos, blockState, kilt$modelData.get());
        if (modelData == ModelData.EMPTY) {
            original.call(instance, blockAndTintGetter, bakedModel, blockState, blockPos, poseStack, vertexConsumer, bl, randomSource, l, i);
        } else {
            instance.tesselateBlock(blockAndTintGetter, bakedModel, blockState, blockPos, poseStack, vertexConsumer, bl, randomSource, l, i, modelData, null);
        }
    }

    @Override
    public void renderBatched(BlockState state, BlockPos pos, BlockAndTintGetter level, PoseStack poseStack, VertexConsumer consumer, boolean checkSides, RandomSource random, ModelData modelData, RenderType renderType) {
        kilt$modelData.set(modelData);
        kilt$renderType.set(renderType);
        this.renderBatched(state, pos, level, poseStack, consumer, checkSides, random);
        // The first values, and no remove(): that one is slow, and this runs for every block in a section.
        kilt$modelData.set(ModelData.EMPTY);
        kilt$renderType.set(null);
    }

    @Forwarder
    private void kilt$forwardRenderBatched(BlockState state, BlockPos pos, BlockAndTintGetter level, PoseStack poseStack, VertexConsumer consumer, boolean checkSides, RandomSource random) {
        this.renderBatched(state, pos, level, poseStack, consumer, checkSides, random, kilt$modelData.get(), kilt$renderType.get());
    }

    // Kilt: NeoForge has this one no more, and whoever draws a block asks for the model's data before.
    @Override
    public void renderBatched(BlockState state, BlockPos pos, BlockAndTintGetter level, PoseStack poseStack, VertexConsumer consumer, boolean checkSides, RandomSource random, ModelData modelData, RenderType renderType, boolean queryModelSpecificData) {
        if (queryModelSpecificData)
            modelData = this.getBlockModel(state).getModelData(level, pos, state, modelData);
        this.renderBatched(state, pos, level, poseStack, consumer, checkSides, random, modelData, renderType);
    }

    @WrapOperation(method = "renderBatched", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/block/ModelBlockRenderer;tesselateBlock(Lnet/minecraft/world/level/BlockAndTintGetter;Lnet/minecraft/client/resources/model/BakedModel;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;ZLnet/minecraft/util/RandomSource;JI)V"))
    private void kilt$tryUseForgeTesselateBatched(ModelBlockRenderer instance, BlockAndTintGetter blockAndTintGetter, BakedModel bakedModel, BlockState blockState, BlockPos blockPos, PoseStack poseStack, VertexConsumer vertexConsumer, boolean bl, RandomSource randomSource, long l, int i, Operation<Void> original) {
        if (kilt$modelData.get() == ModelData.EMPTY && kilt$renderType.get() == null) {
            original.call(instance, blockAndTintGetter, bakedModel, blockState, blockPos, poseStack, vertexConsumer, bl, randomSource, l, i);
        } else {
            instance.tesselateBlock(blockAndTintGetter, bakedModel, blockState, blockPos, poseStack, vertexConsumer, bl, randomSource, l, i, kilt$modelData.get(), kilt$renderType.get());
        }
    }

    @Override
    public void renderSingleBlock(BlockState state, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, int packedOverlay, ModelData modelData, RenderType renderType) {
        kilt$modelData.set(modelData);
        kilt$renderType.set(renderType);
        this.renderSingleBlock(state, poseStack, bufferSource, packedLight, packedOverlay);
        kilt$modelData.set(ModelData.EMPTY);
        kilt$renderType.set(null);
    }

    @Forwarder
    private void kilt$forwardRenderSingleBlock(BlockState state, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        this.renderSingleBlock(state, poseStack, bufferSource, packedLight, packedOverlay, kilt$modelData.get(), kilt$renderType.get());
    }

    @WrapOperation(method = "renderSingleBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/block/ModelBlockRenderer;renderModel(Lcom/mojang/blaze3d/vertex/PoseStack$Pose;Lcom/mojang/blaze3d/vertex/VertexConsumer;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/client/resources/model/BakedModel;FFFII)V"))
    private void kilt$tryUseForgeRenderModel(ModelBlockRenderer instance, PoseStack.Pose pose, VertexConsumer vertexConsumer, BlockState blockState, BakedModel bakedModel, float f, float g, float h, int i, int j, Operation<Void> original, @Local(argsOnly = true) MultiBufferSource bufferSource) {
        var modelData = kilt$modelData.get();
        var mainRenderType = kilt$renderType.get();
        var existingRenderTypes = bakedModel.getRenderTypes(blockState, RandomSource.create(42), modelData);

        if (mainRenderType == null && KiltClientHelper.shouldFallbackToVanilla(modelData, blockState, existingRenderTypes, bakedModel)) {
            original.call(instance, pose, vertexConsumer, blockState, bakedModel, f, g, h, i, j);
            return;
        }

        // Kilt: a model with several layers answers for one of them at a time, and each has its own buffer.
        for (RenderType renderType : existingRenderTypes) {
            var consumer = bufferSource.getBuffer(mainRenderType != null ? mainRenderType : RenderTypeHelper.getEntityRenderType(renderType, false));
            instance.renderModel(pose, consumer, blockState, bakedModel, f, g, h, i, j, modelData, renderType);
        }
    }

    @ModifyReceiver(method = "renderSingleBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/BlockEntityWithoutLevelRenderer;renderByItem(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V"))
    private BlockEntityWithoutLevelRenderer kilt$tryUseForgeRenderItem(BlockEntityWithoutLevelRenderer instance, ItemStack itemStack, ItemDisplayContext itemDisplayContext, PoseStack poseStack, MultiBufferSource multiBufferSource, int i, int j) {
        if (IClientItemExtensions.of(itemStack) == IClientItemExtensions.DEFAULT)
            return instance;

        return IClientItemExtensions.of(itemStack).getCustomRenderer();
    }

    @Override
    public LiquidBlockRenderer getLiquidBlockRenderer() {
        return this.liquidBlockRenderer;
    }
}
