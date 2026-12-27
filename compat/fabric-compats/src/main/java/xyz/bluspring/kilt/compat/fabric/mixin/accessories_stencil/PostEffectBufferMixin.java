// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.compat.fabric.mixin.accessories_stencil;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlConst;
import com.mojang.blaze3d.platform.GlStateManager;
import io.wispforest.accessories.client.PostEffectBuffer;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;

/**
 * NeoForge lets a mod add a stencil to the game's main picture, which gives its depth another format. Accessories
 * copies that depth into a picture of its own before it draws the accessories on the player in its screen, and OpenGL
 * only copies between equal formats: without this the depth stays empty, and all of them are drawn over the player.
 */
@Pseudo
@Mixin(PostEffectBuffer.class)
public abstract class PostEffectBufferMixin {
    @Shadow(remap = false) private RenderTarget framebuffer;

    @WrapMethod(method = "ensureInitialized", remap = false)
    private void kilt$accessories$followMainStencil(Operation<Void> original) {
        var stencil = Minecraft.getInstance().getMainRenderTarget().isStencilEnabled();

        if (this.framebuffer != null && (!stencil || this.framebuffer.isStencilEnabled())) {
            original.call();
            return;
        }

        // Accessories copies from the picture that is drawn on now, and making or changing one lets go of it.
        var drawnOn = GlStateManager.getBoundFramebuffer();
        original.call();

        if (stencil) {
            this.framebuffer.enableStencil();
        }

        GlStateManager._glBindFramebuffer(GlConst.GL_FRAMEBUFFER, drawnOn);
    }
}
