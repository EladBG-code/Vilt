// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.mixin.workarounds.own_name;

import net.neoforged.neoforge.internal.BrandingControl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * The line that NeoForge puts on the title screen. Its text comes from Kilt's copy of NeoForge.
 */
@Mixin(BrandingControl.class)
public abstract class BrandingControlMixin {
    @ModifyArg(method = "computeBranding", at = @At(value = "INVOKE", target = "Lcom/google/common/collect/ImmutableList$Builder;add(Ljava/lang/Object;)Lcom/google/common/collect/ImmutableList$Builder;", ordinal = 1))
    private static Object kilt$nameVilt(Object line) {
        return ((String) line).replace("Kilt/", "Vilt/");
    }
}
