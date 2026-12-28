// Changed for Vilt, 28 December 2026.
package xyz.bluspring.kilt.injects.client;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.neoforged.neoforge.client.ClientHooks;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;

@Mixin(KeyboardHandler.class)
public abstract class KeyboardHandlerInject {
    @Shadow @Final private Minecraft minecraft;

    @WrapMethod(method = "keyPress")
    private void kilt$onKeyPressEvent(long windowPointer, int key, int scanCode, int action, int modifiers, Operation<Void> original) {
        original.call(windowPointer, key, scanCode, action, modifiers);

        // You would think this could be a TAIL injection, but the mixin export disagrees.
        if (windowPointer == this.minecraft.getWindow().getWindow()) {
            // funny workaround to make Hexerei work
            this.kilt$wasKeyPressCancelled = true;
            this.kilt$workaround$handleKeyPressInject(windowPointer, key, scanCode, action, modifiers);

            if (!this.kilt$wasKeyPressCancelled) {
                ClientHooks.onKeyInput(key, scanCode, action, modifiers);
            }
        }
    }

    @Unique private boolean kilt$wasKeyPressCancelled = true;
    @Unique
    private void kilt$workaround$handleKeyPressInject(long windowPointer, int key, int scanCode, int action, int modifiers) {
        this.kilt$wasKeyPressCancelled = false;
    }

    // As in NeoForge, mods hear of a key after the screen only when the screen had no use for it, and can take it then.
    // Before the screen they hear of it in KiltClient.

    @WrapOperation(method = "method_1454", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;keyPressed(III)Z"))
    private static boolean kilt$onScreenKeyPressedPost(Screen instance, int key, int scanCode, int modifiers, Operation<Boolean> original) {
        return original.call(instance, key, scanCode, modifiers) || ClientHooks.onScreenKeyPressedPost(instance, key, scanCode, modifiers);
    }

    @WrapOperation(method = "method_1454", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;keyReleased(III)Z"))
    private static boolean kilt$onScreenKeyReleasedPost(Screen instance, int key, int scanCode, int modifiers, Operation<Boolean> original) {
        return original.call(instance, key, scanCode, modifiers) || ClientHooks.onScreenKeyReleasedPost(instance, key, scanCode, modifiers);
    }

    @WrapOperation(method = {"method_1458", "method_1473"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/events/GuiEventListener;charTyped(CI)Z"))
    private static boolean kilt$onScreenCharTyped(GuiEventListener instance, char codePoint, int modifiers, Operation<Boolean> original) {
        if (ClientHooks.onScreenCharTypedPre((Screen) instance, codePoint, modifiers))
            return true;
        if (original.call(instance, codePoint, modifiers))
            return true;
        ClientHooks.onScreenCharTypedPost((Screen) instance, codePoint, modifiers);
        return false;
    }
}
