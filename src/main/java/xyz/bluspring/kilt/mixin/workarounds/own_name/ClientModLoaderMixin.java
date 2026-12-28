// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.mixin.workarounds.own_name;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.neoforged.neoforge.client.loading.ClientModLoader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The window that says that mods could not be loaded. Its text comes from Kilt's copy of NeoForge.
 */
@Mixin(ClientModLoader.class)
public abstract class ClientModLoaderMixin {
    @ModifyExpressionValue(method = "kilt$displayModErrors", at = @At(value = "CONSTANT", args = "stringValue=Kilt: Failed to load NeoForge mods!"))
    private static String kilt$nameVilt(String title) {
        return title.replace("Kilt:", "Vilt:");
    }
}
