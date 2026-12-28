// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.client.renderer.entity.layers;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.mojang.blaze3d.vertex.PoseStack;
import net.neoforged.neoforge.client.ClientHooks;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.common.extensions.IItemExtension;
import org.spongepowered.asm.mixin.Implements;
import org.spongepowered.asm.mixin.Interface;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.bluspring.kilt.Kilt;
import xyz.bluspring.kilt.helpers.mixin.Forwarder;
import xyz.bluspring.kilt.injections.client.renderer.entity.layers.HumanoidArmorLayerInjection;
import xyz.bluspring.kilt.util.KiltHelper;
import xyz.bluspring.kilt.workarounds.RenderLayerData;
import xyz.bluspring.kilt.workarounds.WrappedModelAsHumanoid;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.armortrim.ArmorTrim;

@Implements(@Interface(iface = HumanoidArmorLayerInjection.class, prefix = "kilt$i$"))
@Mixin(HumanoidArmorLayer.class)
public abstract class HumanoidArmorLayerInject<T extends LivingEntity, M extends HumanoidModel<T>, A extends HumanoidModel<T>> {
    @Shadow protected abstract void renderArmorPiece(PoseStack poseStack, MultiBufferSource bufferSource, T livingEntity, EquipmentSlot slot, int packedLight, A model);
    @Shadow protected abstract void renderModel(PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, A model, int dyeColor, ResourceLocation textureLocation);
    @Shadow protected abstract void renderTrim(Holder<ArmorMaterial> armorMaterial, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, ArmorTrim trim, A model, boolean innerTexture);
    @Shadow protected abstract void renderGlint(PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, A model);

    @Unique private final RenderLayerData kilt$renderLayerData = new RenderLayerData();
    @Unique private final WrappedModelAsHumanoid kilt$wrappedHumanoidModel = new WrappedModelAsHumanoid();

    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V", at = @At("HEAD"))
    private void kilt$updateRenderLayerData(PoseStack poseStack, MultiBufferSource buffer, int packedLight, T livingEntity, float limbSwing, float limbSwingAmount, float partialTicks, float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
        this.kilt$renderLayerData.update(limbSwing, limbSwingAmount, partialTicks, ageInTicks, netHeadYaw, headPitch);
    }

    @Inject(method = "renderArmorPiece", at= @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/layers/HumanoidArmorLayer;setPartVisibility(Lnet/minecraft/client/model/HumanoidModel;Lnet/minecraft/world/entity/EquipmentSlot;)V", shift = At.Shift.AFTER))
    private void kilt$storeCustomArmorModel(PoseStack poseStack, MultiBufferSource bufferSource, T livingEntity, EquipmentSlot slot, int packedLight, A model, CallbackInfo ci, @Share(value = "model", namespace = Kilt.MOD_ID) LocalRef<Model> modelRef, @Local ItemStack stack) {
        modelRef.set(this.getArmorModelHook(livingEntity, stack, slot, model));
    }

    @ModifyVariable(method = "renderArmorPiece", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ArmorMaterial;layers()Ljava/util/List;"), ordinal = 1)
    private int kilt$setupCustomDefaultDyeColor(int original, PoseStack poseStack, MultiBufferSource bufferSource, T livingEntity, EquipmentSlot slot, int packedLight, A model, @Local ItemStack stack, @Share(value = "extensions", namespace = Kilt.MOD_ID) LocalRef<IClientItemExtensions> extensionsRef, @Share(value = "model", namespace = Kilt.MOD_ID) LocalRef<Model> modelRef) {
        extensionsRef.set(IClientItemExtensions.of(stack));
        if (extensionsRef.get() == IClientItemExtensions.DEFAULT)
            return original;

        extensionsRef.get().setupModelAnimations(livingEntity, stack, slot, modelRef.get(), this.kilt$renderLayerData.getLimbSwing(), this.kilt$renderLayerData.getLimbSwingAmount(), this.kilt$renderLayerData.getPartialTicks(), this.kilt$renderLayerData.getAgeInTicks(), this.kilt$renderLayerData.getNetHeadYaw(), this.kilt$renderLayerData.getHeadPitch());
        return extensionsRef.get().getDefaultDyeColor(stack);
    }

    @WrapOperation(method = "renderArmorPiece", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/layers/HumanoidArmorLayer;renderModel(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/model/HumanoidModel;ILnet/minecraft/resources/ResourceLocation;)V"))
    private void kilt$tryRenderModel(HumanoidArmorLayer<T, M, A> instance, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, A humanoidModel, int dyeColor, ResourceLocation resourceLocation, Operation<Void> original, @Share(value = "model", namespace = Kilt.MOD_ID) LocalRef<Model> modelRef, @Share(value = "extensions", namespace = Kilt.MOD_ID) LocalRef<IClientItemExtensions> extensionsRef, @Local ItemStack stack, @Local(argsOnly = true) LivingEntity entity, @Local ArmorMaterial.Layer layer, @Local ArmorMaterial material, @Local boolean flag, @Local(argsOnly = true) EquipmentSlot slot, @Local(ordinal = 1) int fallbackColor) {
        // Kilt: NeoForge asks this for every piece, and mods change the answer. What Minecraft or another mod chose stays
        //       when the answer is only the plain texture of the layer.
        var texture = ClientHooks.getArmorTexture(entity, stack, layer, flag, slot);

        if (extensionsRef.get() != IClientItemExtensions.DEFAULT
            || KiltHelper.INSTANCE.hasMethodOverride(this.getClass(), HumanoidArmorLayer.class, "getArmorModelHook", LivingEntity.class, ItemStack.class, EquipmentSlot.class, HumanoidModel.class)
            || KiltHelper.INSTANCE.hasMethodOverrideWithReturnType(stack.getItem().getClass(), IItemExtension.class, "getArmorTexture", ResourceLocation.class, ItemStack.class, Entity.class, EquipmentSlot.class, ArmorMaterial.Layer.class, boolean.class)
        ) {
            // Kilt: The mod gets the colour of the whole piece for every layer, also for one that Minecraft doesn't dye.
            //       What Minecraft or another mod chose stays when the answer is only the plain colour of the layer.
            int color = extensionsRef.get().getArmorLayerTintColor(stack, entity, layer, material.layers().indexOf(layer), fallbackColor);
            if (color == (layer.dyeable() ? fallbackColor : -1))
                color = dyeColor;

            if (color != 0) {
                original.call(instance, poseStack, bufferSource, packedLight, this.kilt$wrapModel(modelRef.get()), color, texture);
            }
        } else {
            original.call(instance, poseStack, bufferSource, packedLight, humanoidModel, dyeColor, texture.equals(layer.texture(flag)) ? resourceLocation : texture);
        }
    }

    @WrapOperation(method = "renderArmorPiece", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/layers/HumanoidArmorLayer;renderTrim(Lnet/minecraft/core/Holder;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/item/armortrim/ArmorTrim;Lnet/minecraft/client/model/HumanoidModel;Z)V"))
    private void kilt$tryUseWrapperForTrim(HumanoidArmorLayer<T, M, A> instance, Holder<ArmorMaterial> holder, PoseStack poseStack, MultiBufferSource multiBufferSource, int i, ArmorTrim armorTrim, A humanoidModel, boolean bl, Operation<Void> original, @Share(value = "model", namespace = Kilt.MOD_ID) LocalRef<Model> modelRef, @Share(value = "extensions", namespace = Kilt.MOD_ID) LocalRef<IClientItemExtensions> extensionsRef) {
        if (extensionsRef.get() != IClientItemExtensions.DEFAULT || KiltHelper.INSTANCE.hasMethodOverride(this.getClass(), HumanoidArmorLayer.class, "getArmorModelHook", LivingEntity.class, ItemStack.class, EquipmentSlot.class, HumanoidModel.class)) {
            original.call(instance, holder, poseStack, multiBufferSource, i, armorTrim, this.kilt$wrapModel(modelRef.get()), bl);
        } else {
            original.call(instance, holder, poseStack, multiBufferSource, i, armorTrim, humanoidModel, bl);
        }
    }

    @WrapOperation(method = "renderArmorPiece", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/layers/HumanoidArmorLayer;renderGlint(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/model/HumanoidModel;)V"))
    private void kilt$tryUseWrapperForGlint(HumanoidArmorLayer<T, M, A> instance, PoseStack poseStack, MultiBufferSource multiBufferSource, int i, A humanoidModel, Operation<Void> original, @Share(value = "model", namespace = Kilt.MOD_ID) LocalRef<Model> modelRef, @Share(value = "extensions", namespace = Kilt.MOD_ID) LocalRef<IClientItemExtensions> extensionsRef) {
        if (extensionsRef.get() != IClientItemExtensions.DEFAULT || KiltHelper.INSTANCE.hasMethodOverride(this.getClass(), HumanoidArmorLayer.class, "getArmorModelHook", LivingEntity.class, ItemStack.class, EquipmentSlot.class, HumanoidModel.class)) {
            original.call(instance, poseStack, multiBufferSource, i, this.kilt$wrapModel(modelRef.get()));
        } else {
            original.call(instance, poseStack, multiBufferSource, i, humanoidModel);
        }
    }

    protected Model getArmorModelHook(T entity, ItemStack stack, EquipmentSlot slot, A model) {
        return ClientHooks.getArmorModel(entity, stack, slot, model);
    }

    public void kilt$i$renderArmorPiece(PoseStack poseStack, MultiBufferSource bufferSource, T livingEntity, EquipmentSlot slot, int packedLight, A model, float limbSwing, float limbSwingAmount, float partialTicks, float ageInTicks, float netHeadYaw, float headPitch) {
        this.kilt$renderLayerData.update(limbSwing, limbSwingAmount, partialTicks, ageInTicks, netHeadYaw, headPitch);
        this.renderArmorPiece(poseStack, bufferSource, livingEntity, slot, packedLight, model);
    }

    @Forwarder
    private void kilt$forwardRenderArmorPiece(PoseStack poseStack, MultiBufferSource bufferSource, T livingEntity, EquipmentSlot slot, int packedLight, A model) {
        ((HumanoidArmorLayer<T, M, A>) (Object) this).renderArmorPiece(poseStack, bufferSource, livingEntity, slot, packedLight, model,
            this.kilt$renderLayerData.getLimbSwing(), this.kilt$renderLayerData.getLimbSwingAmount(), this.kilt$renderLayerData.getPartialTicks(),
            this.kilt$renderLayerData.getAgeInTicks(), this.kilt$renderLayerData.getNetHeadYaw(), this.kilt$renderLayerData.getHeadPitch());
    }

    // Kilt: NeoForge lets armor have any kind of model. Minecraft's versions, where Fabric mods change things, get it in the form of a humanoid one.
    protected void renderModel(PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, Model model, int dyeColor, ResourceLocation textureLocation) {
        this.renderModel(poseStack, bufferSource, packedLight, this.kilt$wrapModel(model), dyeColor, textureLocation);
    }

    protected void renderTrim(Holder<ArmorMaterial> armorMaterial, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, ArmorTrim trim, Model model, boolean innerTexture) {
        this.renderTrim(armorMaterial, poseStack, bufferSource, packedLight, trim, this.kilt$wrapModel(model), innerTexture);
    }

    protected void renderGlint(PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, Model model) {
        this.renderGlint(poseStack, bufferSource, packedLight, this.kilt$wrapModel(model));
    }

    @Forwarder
    private void kilt$forwardRenderModel(PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, A model, int dyeColor, ResourceLocation textureLocation) {
        this.renderModel(poseStack, bufferSource, packedLight, this.kilt$unwrapModel(model), dyeColor, textureLocation);
    }

    @Forwarder
    private void kilt$forwardRenderTrim(Holder<ArmorMaterial> armorMaterial, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, ArmorTrim trim, A model, boolean innerTexture) {
        this.renderTrim(armorMaterial, poseStack, bufferSource, packedLight, trim, this.kilt$unwrapModel(model), innerTexture);
    }

    @Forwarder
    private void kilt$forwardRenderGlint(PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, A model) {
        this.renderGlint(poseStack, bufferSource, packedLight, this.kilt$unwrapModel(model));
    }

    @Unique
    private A kilt$wrapModel(Model model) {
        if (model instanceof HumanoidModel<?>)
            return (A) model;
        this.kilt$wrappedHumanoidModel.getWrapped().set(model);
        return (A) (HumanoidModel<?>) this.kilt$wrappedHumanoidModel;
    }

    @Unique
    private Model kilt$unwrapModel(A model) {
        return (HumanoidModel<?>) model == this.kilt$wrappedHumanoidModel ? this.kilt$wrappedHumanoidModel.getWrapped().get() : model;
    }
}
