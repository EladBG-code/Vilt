// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.client.gui.screens;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.ClientHooks;
import net.neoforged.neoforge.internal.BrandingControl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.bluspring.kilt.helpers.mixin.OpenHandler;

@Mixin(TitleScreen.class)
public abstract class TitleScreenInject extends Screen {
    protected TitleScreenInject(Component title) {
        super(title);
    }

    // The line with the version is Minecraft's, and Mod Menu writes the number of mods into it. A mod of NeoForge that
    // moves NeoForge's own lines or takes them away finds them here, with the same number in them.
    @WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Ljava/lang/String;III)I"))
    private int kilt$drawBranding(GuiGraphics guiGraphics, Font font, String text, int x, int y, int color, Operation<Integer> original) {
        if (!OpenHandler.isOpen())
            return original.call(guiGraphics, font, text, x, y, color);

        BrandingControl.forEachLine(true, true, (line, branding) ->
            guiGraphics.drawString(font, branding.startsWith("Minecraft ") ? text : branding, x, y - line * (font.lineHeight + 1), color));
        BrandingControl.forEachAboveCopyrightLine((line, branding) ->
            guiGraphics.drawString(font, branding, this.width - font.width(branding), y - (line + 1) * (font.lineHeight + 1), color));
        return 0;
    }

    @Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/LogoRenderer;renderLogo(Lnet/minecraft/client/gui/GuiGraphics;IF)V", shift = At.Shift.AFTER))
    private void kilt$callRenderMainMenu(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci, @Local(ordinal = 2) int i) {
        ClientHooks.renderMainMenu((TitleScreen) (Object) this, guiGraphics, this.font, this.width, this.height, i);
    }
}
