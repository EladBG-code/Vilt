// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injections.client.gui.screens.inventory.tooltip;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.TooltipRenderUtil;

public interface TooltipRenderUtilInjection {
    /** The top and bottom of the background, then of the border, or nothing for Minecraft's own colours. */
    ThreadLocal<int[]> kilt$colors = new ThreadLocal<>();

    static void renderTooltipBackground(GuiGraphics guiGraphics, int x, int y, int width, int height, int z, int backgroundTop, int backgroundBottom, int borderTop, int borderBottom) {
        try {
            kilt$colors.set(new int[] { backgroundTop, backgroundBottom, borderTop, borderBottom });
            TooltipRenderUtil.renderTooltipBackground(guiGraphics, x, y, width, height, z);
        } finally {
            kilt$colors.remove();
        }
    }
}
