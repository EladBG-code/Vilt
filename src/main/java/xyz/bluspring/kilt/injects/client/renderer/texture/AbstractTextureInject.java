// TRACKED HASH: d6c99e89bffae0bd644b2ba83c1c0a920ac2fb71
// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.client.renderer.texture;

import net.minecraft.client.renderer.texture.AbstractTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import xyz.bluspring.kilt.injections.client.renderer.texture.AbstractTextureInjection;

@Mixin(AbstractTexture.class)
public abstract class AbstractTextureInject implements AbstractTextureInjection {
    @Shadow protected boolean blur;
    @Shadow protected boolean mipmap;

    private boolean lastBlur;
    private boolean lastMipmap;

    @Shadow
    public abstract void setFilter(boolean blur, boolean mipmap);

    @Override
    public void setBlurMipmap(boolean blur, boolean mipmap) {
        this.lastBlur = this.blur;
        this.lastMipmap = this.mipmap;
        this.setFilter(blur, mipmap);
    }

    @Override
    public void restoreLastBlurMipmap() {
        this.setFilter(this.lastBlur, this.lastMipmap);
    }
}
