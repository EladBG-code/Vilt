// TRACKED HASH: 732ba9ad75d819b941cd1599e61dbe66dbdce285
// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.client.gui.components;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.DebugScreenOverlay;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

@Mixin(DebugScreenOverlay.class)
public abstract class DebugScreenOverlayInject {
    @Shadow @Final private Minecraft minecraft;

    @ModifyReturnValue(method = "getSystemInformation", at = @At("RETURN"))
    public List<String> kilt$appendEntityTags(List<String> original) {
        if (this.minecraft.showOnlyReducedInfo())
            return original;

        var entity = this.minecraft.crosshairPickEntity;

        if (entity != null) {
            entity.getType().builtInRegistryHolder().tags().forEach(t -> original.add("#" + t.location()));
        }

        return original;
    }

    // Not a Forge patch, but since we're not properly using ForgeGui we're doing this anyway
    /*@Inject(method = "method_51746", at = @At("HEAD")) // TODO: still needed?
    private void kilt$setupBlendState(GuiGraphics guiGraphics, CallbackInfo ci) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
    }*/

    @Shadow
    protected abstract void drawGameInformation(GuiGraphics guiGraphics);

    @Shadow
    protected abstract void drawSystemInformation(GuiGraphics guiGraphics);

    @Shadow
    private void renderLines(GuiGraphics guiGraphics, List<String> lines, boolean leftSide) {
    }

    /** What draws the lines, while they are collected for the screen. */
    @Unique private @Nullable Runnable kilt$drawing;
    @Unique private boolean kilt$collecting;
    @Unique private @Nullable List<String> kilt$collected;

    protected List<String> collectGameInformationText() {
        return this.kilt$collect(() -> this.drawGameInformation(null));
    }

    protected List<String> collectSystemInformationText() {
        return this.kilt$collect(() -> this.drawSystemInformation(null));
    }

    /** The lines that the game's own method would draw. */
    @Unique
    private List<String> kilt$collect(Runnable drawing) {
        this.kilt$collecting = true;
        this.kilt$collected = null;

        try {
            Objects.requireNonNullElse(this.kilt$drawing, drawing).run();
        } finally {
            this.kilt$collecting = false;
        }

        return Objects.requireNonNullElseGet(this.kilt$collected, ArrayList::new);
    }

    /** The lines of one side, or null when the game's method draws none because a mod shows something else there. */
    @Unique
    private @Nullable List<String> kilt$collectForScreen(Supplier<List<String>> side, Runnable drawing) {
        this.kilt$drawing = drawing;

        try {
            var lines = side.get();
            return this.kilt$collected == null ? null : lines;
        } finally {
            this.kilt$drawing = null;
        }
    }

    @WrapOperation(method = {"drawGameInformation", "drawSystemInformation"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/DebugScreenOverlay;renderLines(Lnet/minecraft/client/gui/GuiGraphics;Ljava/util/List;Z)V"))
    private void kilt$collectInsteadOfDrawing(DebugScreenOverlay instance, GuiGraphics guiGraphics, List<String> lines, boolean leftSide, Operation<Void> original) {
        if (this.kilt$collecting)
            this.kilt$collected = new ArrayList<>(lines);
        else
            original.call(instance, guiGraphics, lines, leftSide);
    }

    // Mods get both sides in one event, so the left side waits for the right one.
    @WrapOperation(method = "method_51746", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/DebugScreenOverlay;drawGameInformation(Lnet/minecraft/client/gui/GuiGraphics;)V"))
    private void kilt$collectLeftSide(DebugScreenOverlay instance, GuiGraphics guiGraphics, Operation<Void> original, @Share("left") LocalRef<List<String>> leftRef) {
        leftRef.set(this.kilt$collectForScreen(this::collectGameInformationText, () -> original.call(instance, guiGraphics)));
    }

    @WrapOperation(method = "method_51746", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/DebugScreenOverlay;drawSystemInformation(Lnet/minecraft/client/gui/GuiGraphics;)V"))
    private void kilt$drawBothSides(DebugScreenOverlay instance, GuiGraphics guiGraphics, Operation<Void> original, @Share("left") LocalRef<List<String>> leftRef) {
        var left = leftRef.get();
        var right = this.kilt$collectForScreen(this::collectSystemInformationText, () -> original.call(instance, guiGraphics));
        if (left == null && right == null)
            return;

        var event = new CustomizeGuiOverlayEvent.DebugText(this.minecraft.getWindow(), guiGraphics, this.minecraft.getTimer(), Objects.requireNonNullElseGet(left, ArrayList::new), Objects.requireNonNullElseGet(right, ArrayList::new));
        NeoForge.EVENT_BUS.post(event);

        if (left != null)
            this.renderLines(guiGraphics, event.getLeft(), true);

        if (right != null)
            this.renderLines(guiGraphics, event.getRight(), false);
    }
}
