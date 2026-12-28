// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injections.client.gui;

import org.jetbrains.annotations.Nullable;
import xyz.bluspring.kilt.util.KiltHelper;
import xyz.bluspring.kilt.workarounds.HudLayers;

import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.resources.ResourceLocation;

public interface LayeredDrawInjection {
    default void kilt$nameLayer(HudLayers hud, @Nullable ResourceLocation name, LayeredDraw.Layer layer) {
        throw KiltHelper.createMixinException(LayeredDrawInjection.class, "kilt$nameLayer");
    }

    default boolean kilt$isChangedByFabricMod() {
        throw KiltHelper.createMixinException(LayeredDrawInjection.class, "kilt$isChangedByFabricMod");
    }

    default int kilt$getLayerCount() {
        throw KiltHelper.createMixinException(LayeredDrawInjection.class, "kilt$getLayerCount");
    }
}
