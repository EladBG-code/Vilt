// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.workarounds;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntSupplier;

import net.fabricmc.loader.api.FabricLoader;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.GuiLayerManager;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.resources.ResourceLocation;

/**
 * NeoForge draws everything over the world from one list of named layers. Mods put layers of their own anywhere in it, and move, replace or leave out
 * those of the game. This is that list, and as long as no Fabric mod changes how Minecraft draws, it is drawn just as in NeoForge.
 * <p>
 * Minecraft has a list too, but draws most of what is around the hotbar in one go. Fabric mods change the methods that do that, or put layers of their
 * own in Minecraft's list. So if there is such a mod, Minecraft draws in its own way, and this goes down NeoForge's list along with it: what Minecraft
 * is about to draw is drawn as the layer that it is in NeoForge, after all the layers that stand before it there.
 */
public final class HudLayers extends GuiLayerManager {
    private final LayeredDraw minecraftLayers;
    private final boolean isMinecraftChanged;
    private final Map<LayeredDraw.Layer, ResourceLocation> names = new IdentityHashMap<>();

    // The game's layers in NeoForge's order, and what Minecraft draws for each of them in this frame.
    private final List<ResourceLocation> gameLayers = new ArrayList<>();
    private final Map<ResourceLocation, List<Runnable>> parts = new HashMap<>();

    // Set while Minecraft draws and this goes along.
    private @Nullable GuiGraphics guiGraphics;
    private DeltaTracker deltaTracker;
    private int next;
    private int reached;
    private float top;
    private final Set<ResourceLocation> drawn = new HashSet<>();

    /**
     * @param isMinecraftChanged whether a Fabric mod changes one of the methods in which Minecraft draws several layers
     */
    public HudLayers(LayeredDraw minecraftLayers, boolean isMinecraftChanged) {
        this.minecraftLayers = minecraftLayers;
        this.isMinecraftChanged = isMinecraftChanged || isPortingLibUsed();
    }

    // Porting Lib brings NeoForge's layers to Fabric mods, and draws them from Minecraft's methods.
    private static boolean isPortingLibUsed() {
        return FabricLoader.getInstance().getAllMods().stream()
            .map(mod -> mod.getMetadata())
            .filter(mod -> !mod.getId().startsWith("porting_lib") && !mod.getId().startsWith("kilt"))
            .flatMap(mod -> mod.getDependencies().stream())
            .anyMatch(dependency -> dependency.getModId().startsWith("porting_lib"));
    }

    /**
     * @param name null for the layer in which Minecraft draws several of NeoForge's
     */
    public void nameMinecraftLayer(LayeredDraw.Layer layer, @Nullable ResourceLocation name) {
        this.names.put(layer, name);
    }

    public boolean isKnown(LayeredDraw.Layer layer) {
        return this.names.containsKey(layer);
    }

    public LayeredDraw.Layer getMinecraftLayer(ResourceLocation name) {
        for (var entry : this.names.entrySet()) {
            if (name.equals(entry.getValue())) {
                return entry.getKey();
            }
        }

        // A mod took it out.
        return KILT_EMPTY_LAYER;
    }

    // Only the game adds layers here. Those of mods come in initModdedLayers().
    @Override
    public GuiLayerManager add(ResourceLocation name, LayeredDraw.Layer layer) {
        return this.add(name, layer, false);
    }

    @Override
    public GuiLayerManager add(ResourceLocation name, LayeredDraw.Layer layer, boolean isVanilla) {
        this.gameLayers.add(name);
        this.parts.put(name, new ArrayList<>());
        return super.add(name, layer, isVanilla);
    }

    @Override
    public int getLayerCount() {
        return super.getLayerCount() + (this.mustMinecraftDraw() ? this.minecraftLayers.kilt$getLayerCount() : 0);
    }

    private boolean mustMinecraftDraw() {
        return this.isMinecraftChanged || this.minecraftLayers.kilt$isChangedByFabricMod();
    }

    @Override
    public void render(GuiGraphics guiGraphics, DeltaTracker deltaTracker) {
        if (!this.mustMinecraftDraw()) {
            super.render(guiGraphics, deltaTracker);
            return;
        }

        if (NeoForge.EVENT_BUS.post(new RenderGuiEvent.Pre(guiGraphics, deltaTracker)).isCanceled()) {
            return;
        }

        this.guiGraphics = guiGraphics;
        this.deltaTracker = deltaTracker;
        this.next = 0;
        this.reached = -1;
        this.top = Float.NEGATIVE_INFINITY;
        this.drawn.clear();
        this.parts.values().forEach(List::clear);

        this.minecraftLayers.render(guiGraphics, deltaTracker);
        this.guiGraphics = null;

        NeoForge.EVENT_BUS.post(new RenderGuiEvent.Post(guiGraphics, deltaTracker));
    }

    private boolean isMinecraftDrawing() {
        return this.guiGraphics != null;
    }

    /**
     * Minecraft is about to draw one of the layers in its list.
     *
     * @return false if it has to do so by itself
     */
    public boolean drawMinecraftLayer(LayeredDraw.Layer layer) {
        if (!this.isMinecraftDrawing()) {
            return false;
        }

        var name = this.names.get(layer);
        if (name == null) {
            this.goToTop();
            return false;
        }

        this.drawUntil(this.gameLayers.indexOf(name));
        return true;
    }

    /**
     * Minecraft is about to draw this, which is a part of the given layer.
     */
    public void draw(ResourceLocation name, Runnable part) {
        this.draw(name, () -> 0, part);
    }

    /**
     * Minecraft is about to draw this, which is a part of the given layer.
     *
     * @param shift how far down NeoForge has it from where Minecraft wants it
     */
    public void draw(ResourceLocation name, IntSupplier shift, Runnable part) {
        this.keep(name, shift, part);
        this.drawUntil(name);
    }

    /**
     * Minecraft is about to draw this, but NeoForge has it later. It is drawn with its layer.
     */
    public void keep(ResourceLocation name, IntSupplier shift, Runnable part) {
        if (this.isMinecraftDrawing() && !this.drawn.contains(name)) {
            this.parts.get(name).add(() -> this.drawShifted(shift.getAsInt(), part));
        } else {
            // A mod just wants what Minecraft draws here.
            part.run();
        }
    }

    // Some mods work out for themselves where to draw, so this moves all that is drawn.
    private void drawShifted(int shift, Runnable part) {
        var pose = this.guiGraphics.pose();
        pose.pushPose();
        pose.translate(0f, shift, 0f);
        part.run();
        pose.popPose();
    }

    /**
     * Whether Minecraft drew something for this layer. A mod may have it do so when NeoForge would not.
     */
    public boolean hasParts(ResourceLocation name) {
        return this.isMinecraftDrawing() && !this.parts.get(name).isEmpty();
    }

    /**
     * Draws what Minecraft has for this layer.
     *
     * @return false if Minecraft is not drawing now, so that the layer has to do so by itself
     */
    public boolean drawParts(ResourceLocation name) {
        if (!this.isMinecraftDrawing()) {
            return false;
        }

        this.parts.get(name).forEach(Runnable::run);
        return true;
    }

    /**
     * Minecraft got to this layer, so everything up to it has its turn.
     */
    public void drawUntil(ResourceLocation name) {
        if (this.isMinecraftDrawing()) {
            this.drawUntil(this.gameLayers.indexOf(name));
        }
    }

    /**
     * Minecraft has drawn everything, so what is left in the list has its turn.
     */
    public void drawRest() {
        if (this.isMinecraftDrawing()) {
            this.drawUntil(this.gameLayers.size());
        }
    }

    private void drawUntil(int gameLayer) {
        var layers = (List<NamedLayer>) this.kilt$getLayers();
        this.reached = Math.max(this.reached, gameLayer);

        // The list keeps its order: when a mod has moved a layer of the game to the front, the others wait until Minecraft gets to that one.
        while (this.next < layers.size() && this.gameLayers.indexOf(layers.get(this.next).name()) <= this.reached) {
            var layer = layers.get(this.next++);
            this.drawn.add(layer.name());
            this.goToTop();

            if (!NeoForge.EVENT_BUS.post(new RenderGuiLayerEvent.Pre(this.guiGraphics, this.deltaTracker, layer.name(), layer.layer())).isCanceled()) {
                layer.layer().render(this.guiGraphics, this.deltaTracker);
                NeoForge.EVENT_BUS.post(new RenderGuiLayerEvent.Post(this.guiGraphics, this.deltaTracker, layer.name(), layer.layer()));
            }

            // ImmediatelyFast collects what is drawn and wants this after every layer, in the methods that this stands in for.
            this.guiGraphics.flush();
            this.guiGraphics.pose().translate(0f, 0f, Z_SEPARATION);
            this.top = this.guiGraphics.pose().last().pose().m32();
        }
    }

    // Each layer goes over the last one, also when a mod has moved several of them together and has put the pose back since.
    private void goToTop() {
        float height = this.guiGraphics.pose().last().pose().m32();
        if (height < this.top) {
            this.guiGraphics.pose().translate(0f, 0f, this.top - height);
        }
    }
}
