// TRACKED HASH: 0b3087cc25c2d2fd27ea17dbdbb73d5d1d3d7c79
// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.client.renderer.texture;

import java.util.List;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.logging.LogUtils;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.renderer.texture.Stitcher;
import net.minecraft.client.renderer.texture.StitcherException;

@Mixin(Stitcher.class)
public abstract class StitcherInject {
    private static final Logger LOGGER = LogUtils.getLogger();

    @Inject(method = "stitch", at = @At(value = "NEW", target = "Lnet/minecraft/client/renderer/texture/StitcherException;"))
    private void kilt$tellWhatDoesNotFit(CallbackInfo ci, @Local List<Stitcher.Holder<?>> holders, @Local Stitcher.Holder<?> holder) {
        if (!LOGGER.isInfoEnabled())
            return;

        var text = new StringBuilder("Unable to fit: ").append(holder.entry().name());
        text.append(" - size: ").append(holder.entry().width()).append("x").append(holder.entry().height());
        text.append(" - Maybe try a lower resolution resourcepack?\n");
        holders.forEach(other -> text.append("\t").append(other).append("\n"));
        LOGGER.info(text.toString());
    }
}
