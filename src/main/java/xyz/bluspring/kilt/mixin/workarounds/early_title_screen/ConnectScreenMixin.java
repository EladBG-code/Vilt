// Written for Vilt, 28 December 2026.
package xyz.bluspring.kilt.mixin.workarounds.early_title_screen;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.loading.ClientModLoader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.bluspring.kilt.workarounds.ModsBeforeWorlds;

@Mixin(ConnectScreen.class)
public abstract class ConnectScreenMixin {
    @Inject(method = "startConnecting", at = @At("HEAD"))
    private static void kilt$waitForMods(CallbackInfo ci, @Local(argsOnly = true) Minecraft minecraft) {
        if (ClientModLoader.isLoading()) {
            minecraft.forceSetScreen(new GenericMessageScreen(Component.translatable("connect.connecting")));
            ModsBeforeWorlds.waitForMods(minecraft);
        }
    }
}
