// TRACKED HASH: fd1859323d2b7b647915a5c458b0159a1f4e13b1
// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.client.gui;

import java.util.Iterator;
import java.util.List;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.systems.RenderSystem;
import net.neoforged.fml.common.asm.enumextension.ExtensionInfo;
import net.neoforged.fml.common.asm.enumextension.IExtensibleEnum;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.IClientMobEffectExtensions;
import net.neoforged.neoforge.client.gui.GuiLayerManager;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.EventHooks;
import org.jetbrains.annotations.ApiStatus;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.bluspring.kilt.helpers.mixin.CreateStatic;
import xyz.bluspring.kilt.helpers.mixin.Forwarder;
import xyz.bluspring.kilt.helpers.mixin.GameMethod;
import xyz.bluspring.kilt.injections.client.gui.GuiInjection;
import xyz.bluspring.kilt.util.IteratorWrapper;
import xyz.bluspring.kilt.workarounds.HudLayers;

import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.components.spectator.SpectatorGui;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PlayerRideableJumping;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;

@Mixin(Gui.class)
public abstract class GuiInject implements GuiInjection {
    @Shadow @Final private static ResourceLocation AIR_SPRITE;
    @Shadow @Final private static ResourceLocation AIR_BURSTING_SPRITE;

    @Shadow @Final private LayeredDraw layers;
    @Shadow @Final private Minecraft minecraft;
    @Shadow @Final private RandomSource random;
    @Shadow @Final private ChatComponent chat;
    @Shadow @Final private SpectatorGui spectatorGui;
    @Shadow private int tickCount;
    @Shadow private ItemStack lastToolHighlight;
    @Shadow private int lastHealth;
    @Shadow private int displayHealth;
    @Shadow private long lastHealthTime;
    @Shadow private long healthBlinkTime;

    @Shadow public abstract void renderSavingIndicator(GuiGraphics guiGraphics, DeltaTracker deltaTracker);
    @Shadow protected abstract void renderHotbarAndDecorations(GuiGraphics guiGraphics, DeltaTracker deltaTracker);
    @Shadow protected abstract void renderItemHotbar(GuiGraphics guiGraphics, DeltaTracker deltaTracker);
    @Shadow protected abstract void renderJumpMeter(PlayerRideableJumping rideable, GuiGraphics guiGraphics, int x);
    @Shadow protected abstract boolean isExperienceBarVisible();
    @Shadow protected abstract void renderExperienceBar(GuiGraphics guiGraphics, int x);
    @Shadow protected abstract void renderPlayerHealth(GuiGraphics guiGraphics);
    @Shadow protected abstract void renderHearts(GuiGraphics guiGraphics, Player player, int x, int y, int height, int offsetHeartIndex, float maxHealth, int currentHealth, int displayHealth, int absorptionAmount, boolean renderHighlight);
    @Shadow protected abstract void renderFood(GuiGraphics guiGraphics, Player player, int y, int x);
    @Shadow protected abstract void renderVehicleHealth(GuiGraphics guiGraphics);
    @Shadow protected abstract void renderSelectedItemName(GuiGraphics guiGraphics);
    @Shadow protected abstract Player getCameraPlayer();
    @Shadow protected abstract LivingEntity getPlayerVehicleWithHealth();
    @Shadow protected abstract int getVehicleMaxHearts(LivingEntity vehicle);

    @Shadow
    private static void renderArmor(GuiGraphics guiGraphics, Player player, int y, int heartRows, int height, int x) {
        throw new IllegalStateException();
    }

    @Unique private GuiLayerManager layerManager;
    @Unique private HudLayers kilt$hud; // Vilt: the same as layerManager.

    @Unique public int leftHeight;
    @Unique public int rightHeight;

    @Inject(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/DebugScreenOverlay;<init>(Lnet/minecraft/client/Minecraft;)V"))
    private void kilt$createLayerManager(Minecraft minecraft, CallbackInfo ci) {
        this.kilt$hud = new HudLayers(this.layers, GameMethod.isChangedByFabricMod(this::renderHotbarAndDecorations) || GameMethod.isChangedByFabricMod(this::renderPlayerHealth));
        this.layerManager = this.kilt$hud;
    }

    @Definition(id = "renderCameraOverlays", method = "Lnet/minecraft/client/gui/Gui;renderCameraOverlays(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V")
    @Definition(id = "add", method = "Lnet/minecraft/client/gui/LayeredDraw;add(Lnet/minecraft/client/gui/LayeredDraw$Layer;)Lnet/minecraft/client/gui/LayeredDraw;")
    @Expression("?.add(this::renderCameraOverlays)")
    @WrapOperation(method = "<init>", at = @At("MIXINEXTRAS:EXPRESSION"))
    private LayeredDraw kilt$namedCameraOverlays(LayeredDraw instance, LayeredDraw.Layer layer, Operation<LayeredDraw> original) {
        instance.kilt$nameLayer(this.kilt$hud, VanillaGuiLayers.CAMERA_OVERLAYS, layer);
        return original.call(instance, layer);
    }

    @Definition(id = "renderCrosshair", method = "Lnet/minecraft/client/gui/Gui;renderCrosshair(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V")
    @Definition(id = "add", method = "Lnet/minecraft/client/gui/LayeredDraw;add(Lnet/minecraft/client/gui/LayeredDraw$Layer;)Lnet/minecraft/client/gui/LayeredDraw;")
    @Expression("?.add(this::renderCrosshair)")
    @WrapOperation(method = "<init>", at = @At("MIXINEXTRAS:EXPRESSION"))
    private LayeredDraw kilt$namedCrosshair(LayeredDraw instance, LayeredDraw.Layer layer, Operation<LayeredDraw> original) {
        instance.kilt$nameLayer(this.kilt$hud, VanillaGuiLayers.CROSSHAIR, layer);
        return original.call(instance, layer);
    }

    @Definition(id = "add", method = "Lnet/minecraft/client/gui/LayeredDraw;add(Lnet/minecraft/client/gui/LayeredDraw$Layer;)Lnet/minecraft/client/gui/LayeredDraw;")
    @Definition(id = "renderHotbarAndDecorations", method = "Lnet/minecraft/client/gui/Gui;renderHotbarAndDecorations(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V")
    @Expression("?.add(this::renderHotbarAndDecorations)")
    @WrapOperation(method = "<init>", at = @At("MIXINEXTRAS:EXPRESSION"))
    private LayeredDraw kilt$namedHotbarAndDecorations(LayeredDraw instance, LayeredDraw.Layer layer, Operation<LayeredDraw> original) {
        instance.kilt$nameLayer(this.kilt$hud, null, layer); // Vilt: these are several layers in NeoForge.
        return original.call(instance, layer);
    }

    @Definition(id = "add", method = "Lnet/minecraft/client/gui/LayeredDraw;add(Lnet/minecraft/client/gui/LayeredDraw$Layer;)Lnet/minecraft/client/gui/LayeredDraw;")
    @Definition(id = "renderExperienceLevel", method = "Lnet/minecraft/client/gui/Gui;renderExperienceLevel(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V")
    @Expression("?.add(this::renderExperienceLevel)")
    @WrapOperation(method = "<init>", at = @At("MIXINEXTRAS:EXPRESSION"))
    private LayeredDraw kilt$namedExperienceLevel(LayeredDraw instance, LayeredDraw.Layer layer, Operation<LayeredDraw> original) {
        instance.kilt$nameLayer(this.kilt$hud, VanillaGuiLayers.EXPERIENCE_LEVEL, layer);
        return original.call(instance, layer);
    }

    @Definition(id = "add", method = "Lnet/minecraft/client/gui/LayeredDraw;add(Lnet/minecraft/client/gui/LayeredDraw$Layer;)Lnet/minecraft/client/gui/LayeredDraw;")
    @Definition(id = "renderEffects", method = "Lnet/minecraft/client/gui/Gui;renderEffects(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V")
    @Expression("?.add(this::renderEffects)")
    @WrapOperation(method = "<init>", at = @At("MIXINEXTRAS:EXPRESSION"))
    private LayeredDraw kilt$namedEffects(LayeredDraw instance, LayeredDraw.Layer layer, Operation<LayeredDraw> original) {
        instance.kilt$nameLayer(this.kilt$hud, VanillaGuiLayers.EFFECTS, layer);
        return original.call(instance, layer);
    }

    @Definition(id = "add", method = "Lnet/minecraft/client/gui/LayeredDraw;add(Lnet/minecraft/client/gui/LayeredDraw$Layer;)Lnet/minecraft/client/gui/LayeredDraw;")
    @Definition(id = "method_55808", method = "Lnet/minecraft/client/gui/Gui;method_55808(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V")
    @Expression("?.add(this::method_55808)")
    @WrapOperation(method = "<init>", at = @At("MIXINEXTRAS:EXPRESSION"))
    private LayeredDraw kilt$namedBossOverlay(LayeredDraw instance, LayeredDraw.Layer layer, Operation<LayeredDraw> original) {
        instance.kilt$nameLayer(this.kilt$hud, VanillaGuiLayers.BOSS_OVERLAY, layer);
        return original.call(instance, layer);
    }

    @Definition(id = "add", method = "Lnet/minecraft/client/gui/LayeredDraw;add(Lnet/minecraft/client/gui/LayeredDraw$Layer;)Lnet/minecraft/client/gui/LayeredDraw;")
    @Definition(id = "renderDemoOverlay", method = "Lnet/minecraft/client/gui/Gui;renderDemoOverlay(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V")
    @Expression("?.add(this::renderDemoOverlay)")
    @WrapOperation(method = "<init>", at = @At("MIXINEXTRAS:EXPRESSION"))
    private LayeredDraw kilt$namedDemoOverlay(LayeredDraw instance, LayeredDraw.Layer layer, Operation<LayeredDraw> original) {
        instance.kilt$nameLayer(this.kilt$hud, VanillaGuiLayers.DEMO_OVERLAY, layer);
        return original.call(instance, layer);
    }

    @Definition(id = "add", method = "Lnet/minecraft/client/gui/LayeredDraw;add(Lnet/minecraft/client/gui/LayeredDraw$Layer;)Lnet/minecraft/client/gui/LayeredDraw;")
    @Definition(id = "method_55807", method = "Lnet/minecraft/client/gui/Gui;method_55807(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V")
    @Expression("?.add(this::method_55807)")
    @WrapOperation(method = "<init>", at = @At("MIXINEXTRAS:EXPRESSION"))
    private LayeredDraw kilt$namedDebugOverlay(LayeredDraw instance, LayeredDraw.Layer layer, Operation<LayeredDraw> original) {
        instance.kilt$nameLayer(this.kilt$hud, VanillaGuiLayers.DEBUG_OVERLAY, layer);
        return original.call(instance, layer);
    }

    @Definition(id = "add", method = "Lnet/minecraft/client/gui/LayeredDraw;add(Lnet/minecraft/client/gui/LayeredDraw$Layer;)Lnet/minecraft/client/gui/LayeredDraw;")
    @Definition(id = "renderScoreboardSidebar", method = "Lnet/minecraft/client/gui/Gui;renderScoreboardSidebar(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V")
    @Expression("?.add(this::renderScoreboardSidebar)")
    @WrapOperation(method = "<init>", at = @At("MIXINEXTRAS:EXPRESSION"))
    private LayeredDraw kilt$namedScoreboardSidebar(LayeredDraw instance, LayeredDraw.Layer layer, Operation<LayeredDraw> original) {
        instance.kilt$nameLayer(this.kilt$hud, VanillaGuiLayers.SCOREBOARD_SIDEBAR, layer);
        return original.call(instance, layer);
    }

    @Definition(id = "add", method = "Lnet/minecraft/client/gui/LayeredDraw;add(Lnet/minecraft/client/gui/LayeredDraw$Layer;)Lnet/minecraft/client/gui/LayeredDraw;")
    @Definition(id = "renderOverlayMessage", method = "Lnet/minecraft/client/gui/Gui;renderOverlayMessage(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V")
    @Expression("?.add(this::renderOverlayMessage)")
    @WrapOperation(method = "<init>", at = @At("MIXINEXTRAS:EXPRESSION"))
    private LayeredDraw kilt$namedOverlayMessage(LayeredDraw instance, LayeredDraw.Layer layer, Operation<LayeredDraw> original) {
        instance.kilt$nameLayer(this.kilt$hud, VanillaGuiLayers.OVERLAY_MESSAGE, layer);
        return original.call(instance, layer);
    }

    @Definition(id = "add", method = "Lnet/minecraft/client/gui/LayeredDraw;add(Lnet/minecraft/client/gui/LayeredDraw$Layer;)Lnet/minecraft/client/gui/LayeredDraw;")
    @Definition(id = "renderTitle", method = "Lnet/minecraft/client/gui/Gui;renderTitle(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V")
    @Expression("?.add(this::renderTitle)")
    @WrapOperation(method = "<init>", at = @At("MIXINEXTRAS:EXPRESSION"))
    private LayeredDraw kilt$namedTitle(LayeredDraw instance, LayeredDraw.Layer layer, Operation<LayeredDraw> original) {
        instance.kilt$nameLayer(this.kilt$hud, VanillaGuiLayers.TITLE, layer);
        return original.call(instance, layer);
    }

    @Definition(id = "add", method = "Lnet/minecraft/client/gui/LayeredDraw;add(Lnet/minecraft/client/gui/LayeredDraw$Layer;)Lnet/minecraft/client/gui/LayeredDraw;")
    @Definition(id = "renderChat", method = "Lnet/minecraft/client/gui/Gui;renderChat(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V")
    @Expression("?.add(this::renderChat)")
    @WrapOperation(method = "<init>", at = @At("MIXINEXTRAS:EXPRESSION"))
    private LayeredDraw kilt$namedChat(LayeredDraw instance, LayeredDraw.Layer layer, Operation<LayeredDraw> original) {
        instance.kilt$nameLayer(this.kilt$hud, VanillaGuiLayers.CHAT, layer);
        return original.call(instance, layer);
    }

    @Definition(id = "add", method = "Lnet/minecraft/client/gui/LayeredDraw;add(Lnet/minecraft/client/gui/LayeredDraw$Layer;)Lnet/minecraft/client/gui/LayeredDraw;")
    @Definition(id = "renderTabList", method = "Lnet/minecraft/client/gui/Gui;renderTabList(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V")
    @Expression("?.add(this::renderTabList)")
    @WrapOperation(method = "<init>", at = @At("MIXINEXTRAS:EXPRESSION"))
    private LayeredDraw kilt$namedTabList(LayeredDraw instance, LayeredDraw.Layer layer, Operation<LayeredDraw> original) {
        instance.kilt$nameLayer(this.kilt$hud, VanillaGuiLayers.TAB_LIST, layer);
        return original.call(instance, layer);
    }

    @Definition(id = "add", method = "Lnet/minecraft/client/gui/LayeredDraw;add(Lnet/minecraft/client/gui/LayeredDraw$Layer;)Lnet/minecraft/client/gui/LayeredDraw;")
    @Definition(id = "method_55806", method = "Lnet/minecraft/client/gui/Gui;method_55806(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V")
    @Expression("?.add(this::method_55806)")
    @WrapOperation(method = "<init>", at = @At("MIXINEXTRAS:EXPRESSION"))
    private LayeredDraw kilt$namedSubtitleOverlay(LayeredDraw instance, LayeredDraw.Layer layer, Operation<LayeredDraw> original) {
        instance.kilt$nameLayer(this.kilt$hud, VanillaGuiLayers.SUBTITLE_OVERLAY, layer);
        return original.call(instance, layer);
    }

    @Definition(id = "add", method = "Lnet/minecraft/client/gui/LayeredDraw;add(Lnet/minecraft/client/gui/LayeredDraw$Layer;)Lnet/minecraft/client/gui/LayeredDraw;")
    @Definition(id = "renderSleepOverlay", method = "Lnet/minecraft/client/gui/Gui;renderSleepOverlay(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V")
    @Expression("?.add(this::renderSleepOverlay)")
    @WrapOperation(method = "<init>", at = @At("MIXINEXTRAS:EXPRESSION"))
    private LayeredDraw kilt$namedSleepOverlay(LayeredDraw instance, LayeredDraw.Layer layer, Operation<LayeredDraw> original) {
        instance.kilt$nameLayer(this.kilt$hud, VanillaGuiLayers.SLEEP_OVERLAY, layer);
        return original.call(instance, layer);
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void kilt$addLayers(Minecraft minecraft, CallbackInfo ci) {
        var playerHealthComponents = new GuiLayerManager()
            .add(VanillaGuiLayers.PLAYER_HEALTH, (guiGraphics, deltaTracker) -> this.renderHealthLevel(guiGraphics))
            .add(VanillaGuiLayers.ARMOR_LEVEL, (guiGraphics, deltaTracker) -> this.renderArmorLevel(guiGraphics))
            .add(VanillaGuiLayers.FOOD_LEVEL, (guiGraphics, deltaTracker) -> this.renderFoodLevel(guiGraphics));
        var layers = new GuiLayerManager()
            .add(VanillaGuiLayers.CAMERA_OVERLAYS, this.kilt$hud.getMinecraftLayer(VanillaGuiLayers.CAMERA_OVERLAYS))
            .add(VanillaGuiLayers.CROSSHAIR, this.kilt$hud.getMinecraftLayer(VanillaGuiLayers.CROSSHAIR))
            .add(VanillaGuiLayers.HOTBAR, this::renderHotbar)
            .add(VanillaGuiLayers.JUMP_METER, this::maybeRenderJumpMeter)
            .add(VanillaGuiLayers.EXPERIENCE_BAR, this::maybeRenderExperienceBar)
            .add(playerHealthComponents, () -> this.minecraft.gameMode.canHurtPlayer() || this.kilt$hud.hasParts(VanillaGuiLayers.PLAYER_HEALTH))
            .add(VanillaGuiLayers.VEHICLE_HEALTH, this::maybeRenderVehicleHealth)
            .add(VanillaGuiLayers.AIR_LEVEL, (guiGraphics, deltaTracker) -> {
                if (this.minecraft.gameMode.canHurtPlayer() || this.kilt$hud.hasParts(VanillaGuiLayers.AIR_LEVEL)) {
                    this.renderAirLevel(guiGraphics);
                }
            })
            .add(VanillaGuiLayers.SELECTED_ITEM_NAME, this::maybeRenderSelectedItemName)
            .add(VanillaGuiLayers.SPECTATOR_TOOLTIP, this::maybeRenderSpectatorTooltip)
            .add(VanillaGuiLayers.EXPERIENCE_LEVEL, this.kilt$hud.getMinecraftLayer(VanillaGuiLayers.EXPERIENCE_LEVEL))
            .add(VanillaGuiLayers.EFFECTS, this.kilt$hud.getMinecraftLayer(VanillaGuiLayers.EFFECTS))
            .add(VanillaGuiLayers.BOSS_OVERLAY, this.kilt$hud.getMinecraftLayer(VanillaGuiLayers.BOSS_OVERLAY));
        var layersOverSleep = new GuiLayerManager()
            .add(VanillaGuiLayers.DEMO_OVERLAY, this.kilt$hud.getMinecraftLayer(VanillaGuiLayers.DEMO_OVERLAY))
            .add(VanillaGuiLayers.DEBUG_OVERLAY, this.kilt$hud.getMinecraftLayer(VanillaGuiLayers.DEBUG_OVERLAY))
            .add(VanillaGuiLayers.SCOREBOARD_SIDEBAR, this.kilt$hud.getMinecraftLayer(VanillaGuiLayers.SCOREBOARD_SIDEBAR))
            .add(VanillaGuiLayers.OVERLAY_MESSAGE, this.kilt$hud.getMinecraftLayer(VanillaGuiLayers.OVERLAY_MESSAGE))
            .add(VanillaGuiLayers.TITLE, this.kilt$hud.getMinecraftLayer(VanillaGuiLayers.TITLE))
            .add(VanillaGuiLayers.CHAT, this.kilt$hud.getMinecraftLayer(VanillaGuiLayers.CHAT))
            .add(VanillaGuiLayers.TAB_LIST, this.kilt$hud.getMinecraftLayer(VanillaGuiLayers.TAB_LIST))
            .add(VanillaGuiLayers.SUBTITLE_OVERLAY, this.kilt$hud.getMinecraftLayer(VanillaGuiLayers.SUBTITLE_OVERLAY))
            .add(VanillaGuiLayers.SAVING_INDICATOR, this::renderSavingIndicator); // Neo renders this twice... time to retain that behaviour!

        this.layerManager.add(layers, () -> !minecraft.options.hideGui)
            .add(VanillaGuiLayers.SLEEP_OVERLAY, this.kilt$hud.getMinecraftLayer(VanillaGuiLayers.SLEEP_OVERLAY))
            .add(layersOverSleep, () -> !minecraft.options.hideGui);
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/LayeredDraw;render(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V"))
    private void kilt$renderLayerManager(LayeredDraw instance, GuiGraphics guiGraphics, DeltaTracker deltaTracker, Operation<Void> original) {
        this.leftHeight = 39;
        this.rightHeight = 39;
        this.layerManager.render(guiGraphics, deltaTracker);
    }

    @Definition(id = "itemStack", local = @Local(type = ItemStack.class))
    @Definition(id = "is", method = "Lnet/minecraft/world/item/ItemStack;is(Lnet/minecraft/world/item/Item;)Z")
    @Definition(id = "CARVED_PUMPKIN", field = "Lnet/minecraft/world/level/block/Blocks;CARVED_PUMPKIN:Lnet/minecraft/world/level/block/Block;")
    @Definition(id = "asItem", method = "Lnet/minecraft/world/level/block/Block;asItem()Lnet/minecraft/world/item/Item;")
    @Expression("itemStack.is(CARVED_PUMPKIN.asItem())")
    @WrapOperation(method = "renderCameraOverlays", at = @At("MIXINEXTRAS:EXPRESSION"))
    private boolean kilt$tryRenderHelmetOverlay(ItemStack instance, Item item, Operation<Boolean> original, @Local(argsOnly = true) GuiGraphics guiGraphics, @Local(argsOnly = true) DeltaTracker deltaTracker) {
        var originalValue = original.call(instance, item);

        if (!originalValue) {
            IClientItemExtensions.of(instance).renderHelmetOverlay(instance, this.minecraft.player, guiGraphics, deltaTracker);
        }

        return originalValue;
    }

    @Definition(id = "guiGraphics", local = @Local(type = GuiGraphics.class, argsOnly = true))
    @Definition(id = "guiHeight", method = "Lnet/minecraft/client/gui/GuiGraphics;guiHeight()I")
    @Expression("guiGraphics.guiHeight() - @(68)")
    @ModifyExpressionValue(method = "renderOverlayMessage", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int kilt$tryHandleYShift(int original) {
        int yShift = Math.max(this.leftHeight, this.rightHeight) + (original - 59);
        return Math.max(yShift, original);
    }

    @WrapMethod(method = "renderChat")
    private void kilt$wrapWithGuiEvent(GuiGraphics guiGraphics, DeltaTracker deltaTracker, Operation<Void> original) {
        if (!this.chat.isChatFocused()) {
            var chatBottomMargin = 40;
            var event = NeoForge.EVENT_BUS.post(new CustomizeGuiOverlayEvent.Chat(this.minecraft.getWindow(), guiGraphics, deltaTracker, 0, guiGraphics.guiHeight() - chatBottomMargin));

            guiGraphics.pose().pushPose();
            guiGraphics.pose().translate(event.getPosX(), (event.getPosY() - guiGraphics.guiHeight() + chatBottomMargin) / this.chat.getScale(), 0f);
            original.call(guiGraphics, deltaTracker);
            guiGraphics.pose().popPose();
        } else {
            original.call(guiGraphics, deltaTracker);
        }
    }

    @ModifyExpressionValue(method = "renderEffects", at = @At(value = "INVOKE", target = "Ljava/util/List;iterator()Ljava/util/Iterator;", ordinal = 0))
    private <E extends MobEffectInstance> Iterator<E> kilt$wrapWithVisibleEffectCheck(Iterator<E> original) {
        return new IteratorWrapper<>(original, effect -> {
            var renderer = IClientMobEffectExtensions.of(effect);
            if (!renderer.isVisibleInGui(effect))
                return null;

            return effect;
        });
    }

    @Definition(id = "list", local = @Local(type = List.class))
    @Definition(id = "add", method = "Ljava/util/List;add(Ljava/lang/Object;)Z")
    @Definition(id = "method_18620", method = "Lnet/minecraft/client/gui/Gui;method_18620(Lnet/minecraft/client/gui/GuiGraphics;FIILnet/minecraft/client/renderer/texture/TextureAtlasSprite;)V")
    @Expression("list.add(::method_18620)")
    @WrapOperation(method = "renderEffects", at = @At("MIXINEXTRAS:EXPRESSION"))
    private <E> boolean kilt$checkShouldRenderGuiIcon(List<E> instance, E e, Operation<Boolean> original, @Local MobEffectInstance effect, @Local(argsOnly = true) GuiGraphics guiGraphics, @Local(ordinal = 2) int x, @Local(ordinal = 3) int y, @Local(ordinal = 0) float alpha) {
        var renderer = IClientMobEffectExtensions.of(effect);
        if (renderer.renderGuiIcon(effect, (Gui) (Object) this, guiGraphics, x, y, 0, alpha))
            return false;

        return original.call(instance, e);
    }

    @Unique private int kilt$yShift;

    @Override
    public void renderSelectedItemName(GuiGraphics graphics, int yShift) {
        this.kilt$yShift = yShift;
        this.renderSelectedItemName(graphics);
        this.kilt$yShift = 0;
    }

    @Forwarder
    private void kilt$forwardRenderSelectedItemName(GuiGraphics graphics) {
        this.renderSelectedItemName(graphics, this.kilt$yShift); // Vilt: 0 in NeoForge, and here too unless Minecraft draws the hotbar.
    }

    @WrapOperation(method = "renderSelectedItemName", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/chat/MutableComponent;withStyle(Lnet/minecraft/ChatFormatting;)Lnet/minecraft/network/chat/MutableComponent;", ordinal = 0))
    private MutableComponent kilt$tryUseStyleModifier(MutableComponent instance, ChatFormatting format, Operation<MutableComponent> original) {
        if (this.lastToolHighlight.getRarity().kilt$hasCustomStyleModifier()) {
            return instance.withStyle(this.lastToolHighlight.getRarity().getStyleModifier());
        }

        return original.call(instance, format);
    }

    @ModifyVariable(method = "renderSelectedItemName", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Font;width(Lnet/minecraft/network/chat/FormattedText;)I", ordinal = 0))
    private MutableComponent kilt$wrapWithHighlightTip(MutableComponent original) {
        return this.lastToolHighlight.getHighlightTip(original).copy();
    }

    @ModifyExpressionValue(method = "renderSelectedItemName", at = @At(value = "CONSTANT", args = "intValue=59"))
    private int kilt$tryUseYShift(int original) {
        return Math.max(this.kilt$yShift, original);
    }

    @WrapOperation(method = "renderSelectedItemName", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;drawStringWithBackdrop(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIII)I"))
    private int kilt$tryRenderWithCustomFont(GuiGraphics instance, Font font, Component text, int x, int y, int xOffset, int color, Operation<Integer> original) {
        var kiltFont = IClientItemExtensions.of(this.lastToolHighlight)
            .getFont(this.lastToolHighlight, IClientItemExtensions.FontContext.SELECTED_ITEM_NAME);

        if (kiltFont == null) {
            return original.call(instance, font, text, x, y, xOffset, color);
        } else {
            x = (instance.guiWidth() - kiltFont.width(text)) / 2;
            return original.call(instance, kiltFont, text, x, y, xOffset, color);
        }
    }

    // Kilt: ... why implement demo timer hide?

    // Vilt: The methods from here on draw NeoForge's layers around the hotbar. Minecraft draws all of them in renderHotbarAndDecorations(), and where that
    // method has to run, it hands what it draws to HudLayers. Then these methods draw that.

    private void renderHotbar(GuiGraphics guiGraphics, DeltaTracker deltaTracker) {
        if (!this.kilt$hud.drawParts(VanillaGuiLayers.HOTBAR)) {
            if (this.minecraft.gameMode.getPlayerMode() == GameType.SPECTATOR) {
                this.spectatorGui.renderHotbar(guiGraphics);
            } else {
                this.renderItemHotbar(guiGraphics, deltaTracker);
            }
        }
    }

    @WrapOperation(method = "renderHotbarAndDecorations", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/spectator/SpectatorGui;renderHotbar(Lnet/minecraft/client/gui/GuiGraphics;)V"))
    private void kilt$drawSpectatorHotbar(SpectatorGui instance, GuiGraphics guiGraphics, Operation<Void> original) {
        this.kilt$hud.draw(VanillaGuiLayers.HOTBAR, () -> original.call(instance, guiGraphics));
    }

    @WrapOperation(method = "renderHotbarAndDecorations", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;renderItemHotbar(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V"))
    private void kilt$drawItemHotbar(Gui instance, GuiGraphics guiGraphics, DeltaTracker deltaTracker, Operation<Void> original) {
        this.kilt$hud.draw(VanillaGuiLayers.HOTBAR, () -> original.call(instance, guiGraphics, deltaTracker));
    }

    private void maybeRenderJumpMeter(GuiGraphics guiGraphics, DeltaTracker deltaTracker) {
        PlayerRideableJumping rideable = this.minecraft.player.jumpableVehicle();

        if (!this.kilt$hud.drawParts(VanillaGuiLayers.JUMP_METER) && rideable != null) {
            this.renderJumpMeter(rideable, guiGraphics, guiGraphics.guiWidth() / 2 - 91);
        }
    }

    @WrapOperation(method = "renderHotbarAndDecorations", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;renderJumpMeter(Lnet/minecraft/world/entity/PlayerRideableJumping;Lnet/minecraft/client/gui/GuiGraphics;I)V"))
    private void kilt$drawJumpMeter(Gui instance, PlayerRideableJumping rideable, GuiGraphics guiGraphics, int x, Operation<Void> original) {
        this.kilt$hud.draw(VanillaGuiLayers.JUMP_METER, () -> original.call(instance, rideable, guiGraphics, x));
    }

    private void maybeRenderExperienceBar(GuiGraphics guiGraphics, DeltaTracker deltaTracker) {
        if (!this.kilt$hud.drawParts(VanillaGuiLayers.EXPERIENCE_BAR) && this.minecraft.player.jumpableVehicle() == null && this.isExperienceBarVisible()) {
            this.renderExperienceBar(guiGraphics, guiGraphics.guiWidth() / 2 - 91);
        }
    }

    @WrapOperation(method = "renderHotbarAndDecorations", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;renderExperienceBar(Lnet/minecraft/client/gui/GuiGraphics;I)V"))
    private void kilt$drawExperienceBar(Gui instance, GuiGraphics guiGraphics, int x, Operation<Void> original) {
        this.kilt$hud.draw(VanillaGuiLayers.EXPERIENCE_BAR, () -> original.call(instance, guiGraphics, x));
    }

    @Unique private int kilt$heartsHeight = 10;

    private void renderHealthLevel(GuiGraphics guiGraphics) {
        Player player = this.getCameraPlayer();

        if (this.kilt$hud.drawParts(VanillaGuiLayers.PLAYER_HEALTH)) {
            this.leftHeight += this.kilt$heartsHeight;
        } else if (player != null) {
            int health = Mth.ceil(player.getHealth());
            boolean isBlinking = this.healthBlinkTime > this.tickCount && (this.healthBlinkTime - this.tickCount) / 3L % 2L == 1L;
            long time = Util.getMillis();

            if (health < this.lastHealth && player.invulnerableTime > 0) {
                this.lastHealthTime = time;
                this.healthBlinkTime = this.tickCount + 20;
            } else if (health > this.lastHealth && player.invulnerableTime > 0) {
                this.lastHealthTime = time;
                this.healthBlinkTime = this.tickCount + 10;
            }

            if (time - this.lastHealthTime > 1000L) {
                this.displayHealth = health;
                this.lastHealthTime = time;
            }

            this.lastHealth = health;
            this.random.setSeed(this.tickCount * 312871);

            int x = guiGraphics.guiWidth() / 2 - 91;
            int y = guiGraphics.guiHeight() - this.leftHeight;
            float maxHealth = Math.max((float) player.getAttributeValue(Attributes.MAX_HEALTH), (float) Math.max(this.displayHealth, health));
            int absorption = Mth.ceil(player.getAbsorptionAmount());
            int rows = Mth.ceil((maxHealth + absorption) / 2f / 10f);
            int rowHeight = Math.max(10 - (rows - 2), 3);
            this.leftHeight += (rows - 1) * rowHeight + 10;

            int regeneratingHeart = -1;
            if (player.hasEffect(MobEffects.REGENERATION)) {
                regeneratingHeart = this.tickCount % Mth.ceil(maxHealth + 5f);
            }

            this.minecraft.getProfiler().push("health");
            this.renderHearts(guiGraphics, player, x, y, rowHeight, regeneratingHeart, maxHealth, health, this.displayHealth, absorption, isBlinking);
            this.minecraft.getProfiler().pop();
        }
    }

    @Definition(id = "r", local = @Local(type = int.class, ordinal = 8))
    @Definition(id = "n", local = @Local(type = int.class, ordinal = 4))
    @Expression("r = n - 10")
    @Inject(method = "renderPlayerHealth", at = @At(value = "MIXINEXTRAS:EXPRESSION", shift = At.Shift.AFTER))
    private void kilt$storeHeartsHeight(GuiGraphics guiGraphics, CallbackInfo ci, @Local(ordinal = 6) int p, @Local(ordinal = 7) int q) {
        this.kilt$heartsHeight = (p - 1) * q + 10;
    }

    @WrapOperation(method = "renderPlayerHealth", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;renderHearts(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/world/entity/player/Player;IIIIFIIIZ)V"))
    private void kilt$drawHearts(Gui instance, GuiGraphics guiGraphics, Player player, int x, int y, int height, int offsetHeartIndex, float maxHealth, int currentHealth, int displayHealth, int absorptionAmount, boolean renderHighlight, Operation<Void> original) {
        this.kilt$hud.draw(VanillaGuiLayers.PLAYER_HEALTH, () -> 39 - this.leftHeight,
            () -> original.call(instance, guiGraphics, player, x, y, height, offsetHeartIndex, maxHealth, currentHealth, displayHealth, absorptionAmount, renderHighlight));
    }

    private void renderArmorLevel(GuiGraphics guiGraphics) {
        Player player = this.getCameraPlayer();

        if (player != null) {
            this.minecraft.getProfiler().push("armor");
            if (!this.kilt$hud.drawParts(VanillaGuiLayers.ARMOR_LEVEL)) {
                renderArmor(guiGraphics, player, guiGraphics.guiHeight() - this.leftHeight + 10, 1, 0, guiGraphics.guiWidth() / 2 - 91);
            }
            this.minecraft.getProfiler().pop();

            if (player.getArmorValue() > 0) {
                this.leftHeight += 10;
            }
        }
    }

    // Minecraft draws the armour before the hearts and leaves room for them, NeoForge draws it after them.
    @WrapOperation(method = "renderPlayerHealth", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;renderArmor(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/world/entity/player/Player;IIII)V"))
    private void kilt$keepArmor(GuiGraphics guiGraphics, Player player, int y, int heartRows, int height, int x, Operation<Void> original) {
        this.kilt$hud.keep(VanillaGuiLayers.ARMOR_LEVEL, () -> 39 + (heartRows - 1) * height + 10 - this.leftHeight,
            () -> original.call(guiGraphics, player, y, heartRows, height, x));
    }

    private void renderFoodLevel(GuiGraphics guiGraphics) {
        Player player = this.getCameraPlayer();

        if (player != null) {
            LivingEntity vehicle = this.getPlayerVehicleWithHealth();

            if (this.getVehicleMaxHearts(vehicle) == 0 || this.kilt$hud.hasParts(VanillaGuiLayers.FOOD_LEVEL)) {
                this.minecraft.getProfiler().push("food");
                if (!this.kilt$hud.drawParts(VanillaGuiLayers.FOOD_LEVEL)) {
                    this.renderFood(guiGraphics, player, guiGraphics.guiHeight() - this.rightHeight, guiGraphics.guiWidth() / 2 + 91);
                }
                this.rightHeight += 10;
                this.minecraft.getProfiler().pop();
            }
        }
    }

    @WrapOperation(method = "renderPlayerHealth", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;renderFood(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/world/entity/player/Player;II)V"))
    private void kilt$drawFood(Gui instance, GuiGraphics guiGraphics, Player player, int y, int x, Operation<Void> original) {
        this.kilt$hud.draw(VanillaGuiLayers.FOOD_LEVEL, () -> 39 - this.rightHeight, () -> original.call(instance, guiGraphics, player, y, x));
    }

    private void renderAirLevel(GuiGraphics guiGraphics) {
        Player player = this.getCameraPlayer();

        if (player != null) {
            this.minecraft.getProfiler().push("air");
            int maxAir = player.getMaxAirSupply();
            int air = Math.min(player.getAirSupply(), maxAir);

            if (player.isEyeInFluid(FluidTags.WATER) || air < maxAir || this.kilt$hud.hasParts(VanillaGuiLayers.AIR_LEVEL)) {
                RenderSystem.enableBlend();
                if (!this.kilt$hud.drawParts(VanillaGuiLayers.AIR_LEVEL)) {
                    int x = guiGraphics.guiWidth() / 2 + 91;
                    int y = guiGraphics.guiHeight() - this.rightHeight;
                    int full = Mth.ceil((air - 2) * 10.0 / maxAir);
                    int bursting = Mth.ceil(air * 10.0 / maxAir) - full;

                    for (int i = 0; i < full + bursting; i++) {
                        guiGraphics.blitSprite(i < full ? AIR_SPRITE : AIR_BURSTING_SPRITE, x - i * 8 - 9, y, 9, 9);
                    }
                }
                RenderSystem.disableBlend();
                this.rightHeight += 10;
            }

            this.minecraft.getProfiler().pop();
        }
    }

    // Minecraft draws the air before the mount's hearts and leaves room for them, NeoForge draws it after them.
    @WrapOperation(method = "renderPlayerHealth", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lnet/minecraft/resources/ResourceLocation;IIII)V"))
    private void kilt$keepAir(GuiGraphics instance, ResourceLocation sprite, int x, int y, int width, int height, Operation<Void> original, @Local(ordinal = 13) int w) {
        this.kilt$hud.keep(VanillaGuiLayers.AIR_LEVEL, () -> 39 + 10 * Math.max(w + 1, 1) - this.rightHeight,
            () -> original.call(instance, sprite, x, y, width, height));
    }

    // Minecraft doesn't draw the food of a player who rides. What it has kept of the health so far is all there is.
    @Inject(method = "renderPlayerHealth", at = @At("TAIL"))
    private void kilt$finishHealth(GuiGraphics guiGraphics, CallbackInfo ci) {
        this.kilt$hud.drawUntil(VanillaGuiLayers.FOOD_LEVEL);
    }

    private void maybeRenderVehicleHealth(GuiGraphics guiGraphics, DeltaTracker deltaTracker) {
        if (!this.kilt$hud.drawParts(VanillaGuiLayers.VEHICLE_HEALTH)) {
            this.renderVehicleHealth(guiGraphics);
        }
    }

    @WrapOperation(method = "renderHotbarAndDecorations", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;renderVehicleHealth(Lnet/minecraft/client/gui/GuiGraphics;)V"))
    private void kilt$drawVehicleHealth(Gui instance, GuiGraphics guiGraphics, Operation<Void> original) {
        this.kilt$hud.draw(VanillaGuiLayers.VEHICLE_HEALTH, () -> original.call(instance, guiGraphics));
    }

    @ModifyExpressionValue(method = "renderVehicleHealth", at = @At(value = "CONSTANT", args = "intValue=39"))
    private int kilt$tryRenderVehicleHealthWithRightHeight(int original) {
        int diff = original - 39;
        return this.rightHeight + diff;
    }

    @Inject(method = "renderVehicleHealth", at = @At(value = "INVOKE", target = "Ljava/lang/Math;min(II)I")) // Kilt: this isn't the right injection point, but close enough.
    private void kilt$incrementRightHeight(GuiGraphics guiGraphics, CallbackInfo ci) {
        this.rightHeight += 10;
    }

    private void maybeRenderSelectedItemName(GuiGraphics guiGraphics, DeltaTracker deltaTracker) {
        if (!this.kilt$hud.drawParts(VanillaGuiLayers.SELECTED_ITEM_NAME) && this.minecraft.gameMode.getPlayerMode() != GameType.SPECTATOR) {
            this.renderSelectedItemName(guiGraphics, Math.max(this.leftHeight, this.rightHeight));
        }
    }

    @WrapOperation(method = "renderHotbarAndDecorations", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;renderSelectedItemName(Lnet/minecraft/client/gui/GuiGraphics;)V"))
    private void kilt$drawSelectedItemName(Gui instance, GuiGraphics guiGraphics, Operation<Void> original) {
        this.kilt$hud.draw(VanillaGuiLayers.SELECTED_ITEM_NAME, () -> {
            this.kilt$yShift = Math.max(this.leftHeight, this.rightHeight);
            original.call(instance, guiGraphics);
            this.kilt$yShift = 0;
        });
    }

    private void maybeRenderSpectatorTooltip(GuiGraphics guiGraphics, DeltaTracker deltaTracker) {
        if (!this.kilt$hud.drawParts(VanillaGuiLayers.SPECTATOR_TOOLTIP) && this.minecraft.gameMode.getPlayerMode() == GameType.SPECTATOR && this.minecraft.player.isSpectator()) {
            this.spectatorGui.renderTooltip(guiGraphics);
        }
    }

    @WrapOperation(method = "renderHotbarAndDecorations", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/spectator/SpectatorGui;renderTooltip(Lnet/minecraft/client/gui/GuiGraphics;)V"))
    private void kilt$drawSpectatorTooltip(SpectatorGui instance, GuiGraphics guiGraphics, Operation<Void> original) {
        this.kilt$hud.draw(VanillaGuiLayers.SPECTATOR_TOOLTIP, () -> original.call(instance, guiGraphics));
    }

    @ModifyExpressionValue(method = "renderSpyglassOverlay", at = @At(value = "FIELD", target = "Lnet/minecraft/client/gui/Gui;SPYGLASS_SCOPE_LOCATION:Lnet/minecraft/resources/ResourceLocation;", opcode = Opcodes.GETSTATIC))
    private ResourceLocation kilt$tryUseScopeOverlay(ResourceLocation original) {
        var useItem = this.minecraft.player.getUseItem();
        var extensions = IClientItemExtensions.of(useItem);
        if (extensions != IClientItemExtensions.DEFAULT) {
            return extensions.getScopeOverlayTexture(useItem);
        }

        return original;
    }

    @Definition(id = "itemStack", local = @Local(type = ItemStack.class))
    @Definition(id = "getHoverName", method = "Lnet/minecraft/world/item/ItemStack;getHoverName()Lnet/minecraft/network/chat/Component;")
    @Definition(id = "equals", method = "Lnet/minecraft/network/chat/Component;equals(Ljava/lang/Object;)Z")
    @Definition(id = "lastToolHighlight", field = "Lnet/minecraft/client/gui/Gui;lastToolHighlight:Lnet/minecraft/world/item/ItemStack;")
    @Expression("itemStack.getHoverName().equals(this.lastToolHighlight.getHoverName()) == false")
    @ModifyExpressionValue(method = "tick()V", at = @At("MIXINEXTRAS:EXPRESSION"))
    private boolean kilt$tryCheckHighlightTip(boolean original, @Local ItemStack stack) {
        return original || !stack.getHighlightTip(stack.getHoverName()).equals(this.lastToolHighlight.getHighlightTip(this.lastToolHighlight.getHoverName()));
    }

    @ApiStatus.Internal
    public void initModdedOverlays() {
        this.layerManager.initModdedLayers();
    }

    @Override
    public int getLayerCount() {
        return this.layerManager.getLayerCount();
    }

    @Override
    public int kilt$getLeftHeight() {
        return leftHeight;
    }

    @Override
    public int kilt$getRightHeight() {
        return rightHeight;
    }

    @Override
    public void kilt$setLeftHeight(int value) {
        this.leftHeight = value;
    }

    @Override
    public void kilt$setRightHeight(int value) {
        this.rightHeight = value;
    }

    @Mixin(Gui.HeartType.class)
    public abstract static class HeartTypeInject implements IExtensibleEnum {
        @ModifyReturnValue(method = "forPlayer", at = @At("RETURN"))
        private static Gui.HeartType kilt$firePlayerHeartTypeEvent(Gui.HeartType original, @Local(argsOnly = true) Player player) {
            return EventHooks.firePlayerHeartTypeEvent(player, original);
        }

        @CreateStatic
        private static ExtensionInfo getExtensionInfo() {
            return ExtensionInfo.nonExtended(Gui.HeartType.class);
        }
    }
}
