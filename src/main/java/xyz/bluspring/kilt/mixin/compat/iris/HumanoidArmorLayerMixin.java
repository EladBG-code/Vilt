// Written for Vilt, 25 December 2026.
package xyz.bluspring.kilt.mixin.compat.iris;

import java.util.OptionalInt;

import com.bawnorton.mixinsquared.TargetHandler;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.irisshaders.iris.helpers.EntityState;
import net.irisshaders.iris.shaderpack.materialmap.NamespacedId;
import net.irisshaders.iris.shaderpack.materialmap.WorldRenderingSettings;
import net.irisshaders.iris.uniforms.CapturedRenderingState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.armortrim.ArmorTrim;

/**
 * A shader pack can treat every piece of armor and every trim differently, by an item id that Iris holds while the thing is
 * being drawn. Iris sets it around vanilla's methods only, so this sets it around the ones that NeoForge adds to this layer,
 * which Kilt has in {@code HumanoidArmorLayerInject}.
 */
@IfModLoaded("iris")
@Mixin(value = HumanoidArmorLayer.class, priority = 1010)
public abstract class HumanoidArmorLayerMixin<T extends LivingEntity, M extends HumanoidModel<T>, A extends HumanoidModel<T>> {
    /** The id the shader pack gave this name. Empty when there is no pack, or the pack doesn't tell items apart. */
    @Unique
    private static OptionalInt kilt$shaderPackId(String namespace, String path) {
        var packIds = WorldRenderingSettings.INSTANCE.getItemIds();
        return packIds == null ? OptionalInt.empty() : OptionalInt.of(packIds.getInt(new NamespacedId(namespace, path)));
    }

    @TargetHandler(mixin = "xyz.bluspring.kilt.injects.client.renderer.entity.layers.HumanoidArmorLayerInject", name = "renderArmorPiece")
    @Inject(method = "renderArmorPiece", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/HumanoidModel;copyPropertiesTo(Lnet/minecraft/client/model/HumanoidModel;)V"), require = 0)
    private void kilt$holdArmorId(PoseStack poseStack, MultiBufferSource bufferSource, T livingEntity, EquipmentSlot slot, int packedLight, A model, CallbackInfo ci, @Local ArmorItem armor) {
        var name = BuiltInRegistries.ITEM.getKey(armor);
        kilt$shaderPackId(name.getNamespace(), name.getPath()).ifPresent(CapturedRenderingState.INSTANCE::setCurrentRenderedItem);
    }

    @TargetHandler(mixin = "xyz.bluspring.kilt.injects.client.renderer.entity.layers.HumanoidArmorLayerInject", name = "renderTrim")
    @Inject(method = "@MixinSquared:Handler", at = @At("HEAD"))
    private void kilt$holdTrimId(Holder<ArmorMaterial> armorMaterial, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, ArmorTrim trim, Model model, boolean innerTexture, CallbackInfo ci) {
        // A trim is no item, so packs know it by its material: trim_gold, trim_amethyst and so on
        kilt$shaderPackId("minecraft", "trim_" + trim.material().value().assetName()).ifPresent(EntityState::interposeItemId);
    }

    @TargetHandler(mixin = "xyz.bluspring.kilt.injects.client.renderer.entity.layers.HumanoidArmorLayerInject", name = "renderTrim")
    @Inject(method = "@MixinSquared:Handler", at = @At("TAIL"))
    private void kilt$backToArmorId(Holder<ArmorMaterial> armorMaterial, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, ArmorTrim trim, Model model, boolean innerTexture, CallbackInfo ci) {
        EntityState.restoreItemId();
    }
}
