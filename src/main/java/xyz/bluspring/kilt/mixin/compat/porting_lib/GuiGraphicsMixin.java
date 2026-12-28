// Written for Vilt, 28 December 2026.
package xyz.bluspring.kilt.mixin.compat.porting_lib;

import com.mojang.datafixers.util.Either;
import io.github.fabricators_of_create.porting_lib.gui.events.GatherComponentsEvent;
import io.github.fabricators_of_create.porting_lib.gui.extensions.GuiGraphicsExtension;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.IGuiGraphicsExtension;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.ArrayList;
import java.util.List;

/**
 * Porting Lib gives this class the same methods as NeoForge. The priority is higher than Porting Lib's, or its own would stay.
 */
@Mixin(value = GuiGraphics.class, priority = 1100)
public abstract class GuiGraphicsMixin implements GuiGraphicsExtension, IGuiGraphicsExtension {
    @Shadow
    public abstract int guiWidth();

    @Shadow
    public abstract int guiHeight();

    // The tooltip of an item: mods for Fabric hear of it from Porting Lib, and then mods for NeoForge from NeoForge.
    @Override
    public void renderComponentTooltip(Font font, List<? extends FormattedText> tooltips, int mouseX, int mouseY, ItemStack stack) {
        List<Either<FormattedText, TooltipComponent>> elements = new ArrayList<>();
        for (FormattedText text : tooltips)
            elements.add(Either.left(text));

        var event = new GatherComponentsEvent(stack, this.guiWidth(), this.guiHeight(), elements, -1);
        event.sendEvent();
        if (!event.isCanceled())
            ((GuiGraphics) (Object) this).renderComponentTooltipFromElements(font, event.getTooltipElements(), mouseX, mouseY, stack);
    }

    // The rest stands in an interface of each of the two, and Java stops the game where nobody says which one it is.
    @Override
    public int getColorFromFormattingCharacter(char c, boolean isLighter) {
        return IGuiGraphicsExtension.super.getColorFromFormattingCharacter(c, isLighter);
    }

    @Override
    public int drawScrollingString(Font font, Component text, int minX, int maxX, int y, int color) {
        return IGuiGraphicsExtension.super.drawScrollingString(font, text, minX, maxX, y, color);
    }

    @Override
    public void blitWithBorder(ResourceLocation texture, int x, int y, int u, int v, int width, int height, int textureWidth, int textureHeight, int borderSize) {
        IGuiGraphicsExtension.super.blitWithBorder(texture, x, y, u, v, width, height, textureWidth, textureHeight, borderSize);
    }

    @Override
    public void blitWithBorder(ResourceLocation texture, int x, int y, int u, int v, int width, int height, int textureWidth, int textureHeight, int topBorder, int bottomBorder, int leftBorder, int rightBorder) {
        IGuiGraphicsExtension.super.blitWithBorder(texture, x, y, u, v, width, height, textureWidth, textureHeight, topBorder, bottomBorder, leftBorder, rightBorder);
    }

    @Override
    public void blitInscribed(ResourceLocation texture, int x, int y, int boundsWidth, int boundsHeight, int rectWidth, int rectHeight) {
        IGuiGraphicsExtension.super.blitInscribed(texture, x, y, boundsWidth, boundsHeight, rectWidth, rectHeight);
    }

    @Override
    public void blitInscribed(ResourceLocation texture, int x, int y, int boundsWidth, int boundsHeight, int rectWidth, int rectHeight, boolean centerX, boolean centerY) {
        IGuiGraphicsExtension.super.blitInscribed(texture, x, y, boundsWidth, boundsHeight, rectWidth, rectHeight, centerX, centerY);
    }
}
