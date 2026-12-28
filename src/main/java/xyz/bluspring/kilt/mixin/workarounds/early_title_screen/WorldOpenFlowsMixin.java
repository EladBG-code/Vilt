// Written for Vilt, 28 December 2026.
package xyz.bluspring.kilt.mixin.workarounds.early_title_screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.worldselection.WorldOpenFlows;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.bluspring.kilt.workarounds.ModsBeforeWorlds;

@Mixin(WorldOpenFlows.class)
public abstract class WorldOpenFlowsMixin {
    @Shadow @Final
    private Minecraft minecraft;

    // By then the game shows that it is reading the world.
    @Inject(method = {"openWorld", "createFreshLevel"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;forceSetScreen(Lnet/minecraft/client/gui/screens/Screen;)V", shift = At.Shift.AFTER))
    private void kilt$waitForMods(CallbackInfo ci) {
        ModsBeforeWorlds.waitForMods(this.minecraft);
    }
}
