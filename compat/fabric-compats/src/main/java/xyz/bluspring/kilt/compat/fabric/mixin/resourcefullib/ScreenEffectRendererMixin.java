// Written for Vilt, 28 December 2026.
package xyz.bluspring.kilt.compat.fabric.mixin.resourcefullib;

import com.bawnorton.mixinsquared.TargetHandler;
import com.mojang.blaze3d.vertex.PoseStack;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import com.teamresourceful.resourcefullib.client.fluid.fabric.EntityFluidEyesHook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.bluspring.kilt.compat.fabric.resourcefullib.KiltResourcefulLibCompat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ScreenEffectRenderer;

/** NeoForge asks the type of a fluid what to draw over the screen, so Resourceful Lib's own way for Fabric would draw it a second time. */
@IfModLoaded("resourcefullib")
@Mixin(value = ScreenEffectRenderer.class, priority = 1500)
public abstract class ScreenEffectRendererMixin {
    @TargetHandler(mixin = "com.teamresourceful.resourcefullib.mixins.fabric.ScreenEffectRendererMixin", name = "rlib_renderScreenEffect")
    @Inject(method = "@MixinSquared:Handler", at = @At("HEAD"), cancellable = true, require = 0)
    private static void kilt$leaveOverlayToFluidType(Minecraft minecraft, PoseStack poseStack, CallbackInfo fabric, CallbackInfo ci) {
        if (minecraft.player instanceof EntityFluidEyesHook hook && KiltResourcefulLibCompat.hasFluidType(hook.rlib$getEyesFluid()))
            ci.cancel();
    }
}
