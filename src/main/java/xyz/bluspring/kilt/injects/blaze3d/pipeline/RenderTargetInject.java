// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.blaze3d.pipeline;

import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.bluspring.kilt.injections.blaze3d.pipeline.RenderTargetInjection;

// The priority is above the one of Porting Lib, whose field is used here.
@Mixin(value = RenderTarget.class, priority = 1100)
public abstract class RenderTargetInject implements RenderTargetInjection {
    // Kilt: stencil stuff is handled by Porting Lib
    @SuppressWarnings({"MixinAnnotationTarget", "UnresolvedMixinReference"})
    @Shadow(remap = false)
    private boolean port_lib$stencilEnabled;

    @Shadow public int viewWidth;
    @Shadow public int viewHeight;

    private boolean stencilEnabled;
    @Unique private boolean kilt$lastStencilEnabled;

    @Shadow
    public abstract void resize(int width, int height, boolean clearError);

    // A mod may have changed either of the two fields since the last time, without the methods for it.
    @Inject(method = "createBuffers", at = @At("HEAD"))
    private void kilt$shareStencilWithPortingLib(int width, int height, boolean clearError, CallbackInfo ci) {
        if (this.stencilEnabled == this.kilt$lastStencilEnabled)
            this.stencilEnabled = this.port_lib$stencilEnabled;

        this.port_lib$stencilEnabled = this.stencilEnabled;
        this.kilt$lastStencilEnabled = this.stencilEnabled;
    }

    @Override
    public void enableStencil() {
        this.kilt$setStencilEnabled(true);
    }

    @Override
    public void disableStencil() {
        this.kilt$setStencilEnabled(false);
    }

    @Unique
    private void kilt$setStencilEnabled(boolean enabled) {
        if (this.isStencilEnabled() == enabled)
            return;

        this.stencilEnabled = enabled;
        this.port_lib$stencilEnabled = enabled;
        this.resize(this.viewWidth, this.viewHeight, Minecraft.ON_OSX);
    }

    @Override
    public boolean isStencilEnabled() {
        return this.stencilEnabled == this.kilt$lastStencilEnabled ? this.port_lib$stencilEnabled : this.stencilEnabled;
    }
}
