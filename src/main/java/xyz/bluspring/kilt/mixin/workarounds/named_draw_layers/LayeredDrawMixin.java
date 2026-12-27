// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.mixin.workarounds.named_draw_layers;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.bluspring.kilt.helpers.mixin.GameMethod;
import xyz.bluspring.kilt.injections.client.gui.LayeredDrawInjection;
import xyz.bluspring.kilt.workarounds.HudLayers;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.resources.ResourceLocation;

@Mixin(LayeredDraw.class)
public abstract class LayeredDrawMixin implements LayeredDrawInjection {
    @Shadow @Final private List<LayeredDraw.Layer> layers;
    @Shadow public abstract void render(GuiGraphics guiGraphics, DeltaTracker deltaTracker);
    @Shadow protected abstract void renderInner(GuiGraphics guiGraphics, DeltaTracker deltaTracker);

    // Vilt: only for the layers of the game's HUD, null in any other.
    @Unique private @Nullable HudLayers kilt$hud;
    @Unique private final Map<LayeredDraw.Layer, LayeredDraw> kilt$innerDraws = new IdentityHashMap<>();

    @Override
    public void kilt$nameLayer(HudLayers hud, @Nullable ResourceLocation name, LayeredDraw.Layer layer) {
        this.kilt$hud = hud;
        hud.nameMinecraftLayer(layer, name);
    }

    @WrapOperation(method = "add(Lnet/minecraft/client/gui/LayeredDraw;Ljava/util/function/BooleanSupplier;)Lnet/minecraft/client/gui/LayeredDraw;", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/LayeredDraw;add(Lnet/minecraft/client/gui/LayeredDraw$Layer;)Lnet/minecraft/client/gui/LayeredDraw;"))
    private LayeredDraw kilt$rememberInnerDraw(LayeredDraw instance, LayeredDraw.Layer layer, Operation<LayeredDraw> original, @Local(argsOnly = true) LayeredDraw layeredDraw) {
        this.kilt$innerDraws.put(layer, layeredDraw);
        return original.call(instance, layer);
    }

    @Override
    public boolean kilt$isChangedByFabricMod() {
        if (this.kilt$hud == null || GameMethod.isChangedByFabricMod(this::render) || GameMethod.isChangedByFabricMod(this::renderInner)) {
            return true;
        }

        for (LayeredDraw.Layer layer : this.layers) {
            LayeredDraw inner = this.kilt$innerDraws.get(layer);

            if (inner == null ? !this.kilt$hud.isKnown(layer) : inner.kilt$isChangedByFabricMod()) {
                return true;
            }
        }

        return false;
    }

    @Override
    public int kilt$getLayerCount() {
        int count = this.layers.size();

        for (LayeredDraw draw : this.kilt$innerDraws.values()) {
            count += draw.kilt$getLayerCount();
        }

        return count;
    }

    @WrapOperation(method = "renderInner", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/LayeredDraw$Layer;render(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V"))
    private void kilt$renderAsNamedLayer(LayeredDraw.Layer instance, GuiGraphics guiGraphics, DeltaTracker deltaTracker, Operation<Void> original) {
        if (this.kilt$hud == null || !this.kilt$hud.drawMinecraftLayer(instance)) {
            original.call(instance, guiGraphics, deltaTracker);
        }
    }

    @Inject(method = "render", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;popPose()V"))
    private void kilt$renderRestOfNamedLayers(GuiGraphics guiGraphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        if (this.kilt$hud != null) {
            this.kilt$hud.drawRest();
        }
    }
}
