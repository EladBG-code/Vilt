// TRACKED HASH: 8163397c1ab77801d2732a96d6b5fb5aeec201ba
// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.client.gui.screens.inventory.tooltip;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import xyz.bluspring.kilt.helpers.mixin.CreateStatic;
import xyz.bluspring.kilt.helpers.mixin.Forwarder;
import xyz.bluspring.kilt.injections.client.gui.screens.inventory.tooltip.TooltipRenderUtilInjection;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.TooltipRenderUtil;

@Mixin(TooltipRenderUtil.class)
public abstract class TooltipRenderUtilInject implements TooltipRenderUtilInjection {
    @Unique private static final ThreadLocal<int[]> kilt$colors = TooltipRenderUtilInjection.kilt$colors;

    @Shadow
    public static void renderTooltipBackground(GuiGraphics guiGraphics, int x, int y, int width, int height, int z) {}

    @Shadow
    private static void renderVerticalLineGradient(GuiGraphics guiGraphics, int x, int y, int length, int z, int topColor, int bottomColor) {}

    @CreateStatic
    private static void renderTooltipBackground(GuiGraphics guiGraphics, int x, int y, int width, int height, int z, int backgroundTop, int backgroundBottom, int borderTop, int borderBottom) {
        try {
            kilt$colors.set(new int[] { backgroundTop, backgroundBottom, borderTop, borderBottom });
            renderTooltipBackground(guiGraphics, x, y, width, height, z);
        } finally {
            kilt$colors.remove();
        }
    }

    @Forwarder
    private static void kilt$forwardTooltipBackground(GuiGraphics guiGraphics, int x, int y, int width, int height, int z) {
        renderTooltipBackground(guiGraphics, x, y, width, height, z, kilt$getColor(0, 0xF0100010), kilt$getColor(1, 0xF0100010), kilt$getColor(2, 0x505000FF), kilt$getColor(3, 0x5028007F));
    }

    @Unique
    private static int kilt$getColor(int index, int color) {
        int[] colors = kilt$colors.get();
        return colors == null ? color : colors[index];
    }

    @CreateStatic
    private static void renderRectangle(GuiGraphics guiGraphics, int x, int y, int width, int height, int z, int color, int colorTo) {
        guiGraphics.fillGradient(x, y, x + width, y + height, z, color, colorTo);
    }

    @ModifyArg(method = "renderTooltipBackground", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/tooltip/TooltipRenderUtil;renderHorizontalLine(Lnet/minecraft/client/gui/GuiGraphics;IIIII)V", ordinal = 0), index = 5)
    private static int kilt$useTopColor(int color) {
        return kilt$getColor(0, color);
    }

    @ModifyArg(method = "renderTooltipBackground", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/tooltip/TooltipRenderUtil;renderHorizontalLine(Lnet/minecraft/client/gui/GuiGraphics;IIIII)V", ordinal = 1), index = 5)
    private static int kilt$useBottomColor(int color) {
        return kilt$getColor(1, color);
    }

    @WrapOperation(method = "renderTooltipBackground", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/tooltip/TooltipRenderUtil;renderRectangle(Lnet/minecraft/client/gui/GuiGraphics;IIIIII)V"))
    private static void kilt$fillWithGradient(GuiGraphics guiGraphics, int x, int y, int width, int height, int z, int color, Operation<Void> original) {
        if (kilt$colors.get() == null)
            original.call(guiGraphics, x, y, width, height, z, color);
        else
            renderRectangle(guiGraphics, x, y, width, height, z, kilt$getColor(0, color), kilt$getColor(1, color));
    }

    @WrapOperation(method = "renderTooltipBackground", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/tooltip/TooltipRenderUtil;renderVerticalLine(Lnet/minecraft/client/gui/GuiGraphics;IIIII)V"))
    private static void kilt$drawSidesWithGradient(GuiGraphics guiGraphics, int x, int y, int length, int z, int color, Operation<Void> original) {
        if (kilt$colors.get() == null)
            original.call(guiGraphics, x, y, length, z, color);
        else
            renderVerticalLineGradient(guiGraphics, x, y, length, z, kilt$getColor(0, color), kilt$getColor(1, color));
    }

    @ModifyArg(method = "renderTooltipBackground", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/tooltip/TooltipRenderUtil;renderFrameGradient(Lnet/minecraft/client/gui/GuiGraphics;IIIIIII)V"), index = 6)
    private static int kilt$useBorderTopColor(int color) {
        return kilt$getColor(2, color);
    }

    @ModifyArg(method = "renderTooltipBackground", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/tooltip/TooltipRenderUtil;renderFrameGradient(Lnet/minecraft/client/gui/GuiGraphics;IIIIIII)V"), index = 7)
    private static int kilt$useBorderBottomColor(int color) {
        return kilt$getColor(3, color);
    }
}
