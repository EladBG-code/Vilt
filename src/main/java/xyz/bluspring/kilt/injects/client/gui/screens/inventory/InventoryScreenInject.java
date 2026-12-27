// TRACKED HASH: c029261ae38cc61261096fafc56f6cf6b641dbe9
// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.client.gui.screens.inventory;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import xyz.bluspring.kilt.helpers.mixin.CreateStatic;
import xyz.bluspring.kilt.helpers.mixin.Forwarder;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.LivingEntity;

@Mixin(InventoryScreen.class)
public abstract class InventoryScreenInject {
    // The angles that a mod wants, or null when the entity follows the mouse.
    @Unique private static float @Nullable [] kilt$angles;

    @Shadow
    public static void renderEntityInInventoryFollowsMouse(GuiGraphics graphics, int x1, int y1, int x2, int y2, int scale, float yOffset, float mouseX, float mouseY, LivingEntity entity) {}

    @CreateStatic
    private static void renderEntityInInventoryFollowsAngle(GuiGraphics graphics, int x1, int y1, int x2, int y2, int scale, float yOffset, float angleXComponent, float angleYComponent, LivingEntity entity) {
        try {
            kilt$angles = new float[] { angleXComponent, angleYComponent };
            renderEntityInInventoryFollowsMouse(graphics, x1, y1, x2, y2, scale, yOffset, 0.0F, 0.0F, entity);
        } finally {
            kilt$angles = null;
        }
    }

    @Forwarder("renderEntityInInventoryFollowsMouse")
    private static void kilt$forwardFollowsMouse(GuiGraphics graphics, int x1, int y1, int x2, int y2, int scale, float yOffset, float mouseX, float mouseY, LivingEntity entity) {
        renderEntityInInventoryFollowsAngle(graphics, x1, y1, x2, y2, scale, yOffset, kilt$getAngle(x1, x2, mouseX), kilt$getAngle(y1, y2, mouseY), entity);
    }

    @Unique
    private static float kilt$getAngle(int start, int end, float mouse) {
        return (float) Math.atan(((start + end) / 2.0F - mouse) / 40.0F);
    }

    @ModifyExpressionValue(method = "renderEntityInInventoryFollowsMouse", at = @At(value = "INVOKE", target = "Ljava/lang/Math;atan(D)D", ordinal = 0))
    private static double kilt$useAngleX(double angle) {
        return kilt$angles == null ? angle : kilt$angles[0];
    }

    @ModifyExpressionValue(method = "renderEntityInInventoryFollowsMouse", at = @At(value = "INVOKE", target = "Ljava/lang/Math;atan(D)D", ordinal = 1))
    private static double kilt$useAngleY(double angle) {
        return kilt$angles == null ? angle : kilt$angles[1];
    }
}
