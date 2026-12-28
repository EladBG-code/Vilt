// Written for Vilt, 28 December 2026.
package xyz.bluspring.kilt.mixin.workarounds.early_title_screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.bluspring.kilt.workarounds.ModsBeforeWorlds;

@Mixin(CreateWorldScreen.class)
public abstract class CreateWorldScreenMixin {
    // By then the game shows that it is preparing for a new world.
    @Inject(method = "openFresh", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/worldselection/CreateWorldScreen;queueLoadScreen(Lnet/minecraft/client/Minecraft;Lnet/minecraft/network/chat/Component;)V", shift = At.Shift.AFTER))
    private static void kilt$waitForMods(Minecraft minecraft, Screen lastScreen, CallbackInfo ci) {
        ModsBeforeWorlds.waitForMods(minecraft);
    }
}
