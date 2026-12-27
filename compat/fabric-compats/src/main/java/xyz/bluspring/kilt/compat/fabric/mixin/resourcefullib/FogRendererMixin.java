// Written for Vilt, 28 December 2026.
package xyz.bluspring.kilt.compat.fabric.mixin.resourcefullib;

import com.bawnorton.mixinsquared.TargetHandler;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.bluspring.kilt.compat.fabric.resourcefullib.KiltResourcefulLibCompat;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;

/** NeoForge asks the type of a fluid for its fog, so Resourceful Lib's own way for Fabric would do it a second time. */
@IfModLoaded("resourcefullib")
@Mixin(value = FogRenderer.class, priority = 1500)
public abstract class FogRendererMixin {
    @TargetHandler(mixin = "com.teamresourceful.resourcefullib.mixins.fabric.FogRendererMixin", name = "setupFog")
    @Inject(method = "@MixinSquared:Handler", at = @At("HEAD"), cancellable = true, require = 0)
    private static void kilt$leaveFogToFluidType(Camera camera, FogRenderer.FogMode fogMode, float farPlaneDistance, boolean shouldCreateFog, float partialTick, CallbackInfo fabric, CallbackInfo ci) {
        if (KiltResourcefulLibCompat.hasFluidType(camera.getEntity().level().getFluidState(camera.getBlockPosition())))
            ci.cancel();
    }

    @TargetHandler(mixin = "com.teamresourceful.resourcefullib.mixins.fabric.FogRendererMixin", name = "setupColor")
    @Inject(method = "@MixinSquared:Handler", at = @At("HEAD"), cancellable = true, require = 0)
    private static void kilt$leaveColorToFluidType(Camera camera, float partialTick, ClientLevel level, int renderDistanceChunks, float bossColorModifier, CallbackInfo fabric, CallbackInfo ci) {
        if (KiltResourcefulLibCompat.hasFluidType(camera.getEntity().level().getFluidState(camera.getBlockPosition())))
            ci.cancel();
    }
}
