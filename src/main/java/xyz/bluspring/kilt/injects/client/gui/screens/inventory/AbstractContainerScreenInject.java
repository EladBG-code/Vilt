// TRACKED HASH: c7da1c1b82a8d0a88d3f2a674ea41109be948d6c
// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.client.gui.screens.inventory;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ContainerScreenEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.bluspring.kilt.helpers.mixin.CreateStatic;
import xyz.bluspring.kilt.helpers.mixin.OpenHandler;
import xyz.bluspring.kilt.injections.client.gui.screens.inventory.AbstractContainerScreenInjection;
import xyz.bluspring.kilt.mixin.client.gui.screens.inventory.AbstractContainerScreenAccessor;
import xyz.bluspring.kilt.util.KiltHelper;

import java.util.List;
import java.util.Optional;

@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenInject extends Screen implements AbstractContainerScreenInjection {
    protected AbstractContainerScreenInject(Component component) {
        super(component);
    }

    @Shadow @Nullable protected Slot hoveredSlot;
    @Shadow protected int leftPos;
    @Shadow protected int topPos;
    @Shadow protected int imageWidth;
    @Shadow protected int imageHeight;

    // Kilt: Moved ContainerScreenEvent.Render.Background to ScreenInject

    // Kilt: While this is set, the highlight of a slot is only asked for, and not drawn.
    @Unique private static boolean kilt$askingForHighlight;
    @Unique @Nullable private static Integer kilt$askedHighlight;

    @WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/inventory/Slot;isHighlightable()Z"))
    private boolean kilt$askForHighlight(Slot instance, Operation<Boolean> original, @Local(argsOnly = true) GuiGraphics guiGraphics, @Local(argsOnly = true, ordinal = 0) int mouseX, @Local(argsOnly = true, ordinal = 1) int mouseY, @Local(argsOnly = true) float partialTick) {
        // Kilt: A screen with a highlight of its own draws it here. Any other one is drawn by the game right after this, with the
        //       colour that comes out of NeoForge's version, so that what Fabric mods do to the game's own call counts as well.
        kilt$askedHighlight = null;
        kilt$askingForHighlight = !KiltHelper.INSTANCE.hasMethodOverride(this.getClass(), AbstractContainerScreen.class, "renderSlotHighlight", GuiGraphics.class, Slot.class, int.class, int.class, float.class);

        try {
            this.renderSlotHighlight(guiGraphics, instance, mouseX, mouseY, partialTick);
        } finally {
            kilt$askingForHighlight = false;
        }

        return kilt$askedHighlight != null;
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;renderSlotHighlight(Lnet/minecraft/client/gui/GuiGraphics;III)V"))
    private void kilt$drawAskedHighlight(GuiGraphics guiGraphics, int x, int y, int blitOffset, Operation<Void> original) {
        if (kilt$askedHighlight != null)
            AbstractContainerScreenInjection.kilt$slotColor.set(kilt$askedHighlight);

        original.call(guiGraphics, x, y, blitOffset);
        AbstractContainerScreenInjection.kilt$slotColor.set(defaultSlotColor);
    }

    @Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;renderLabels(Lnet/minecraft/client/gui/GuiGraphics;II)V", shift = At.Shift.AFTER))
    private void kilt$callRenderForegroundEvent(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        NeoForge.EVENT_BUS.post(new ContainerScreenEvent.Render.Foreground((AbstractContainerScreen<?>) (Object) this, guiGraphics, mouseX, mouseY));
    }

    @CreateStatic
    private static void renderSlotHighlight(GuiGraphics guiGraphics, int x, int y, int blitOffset, int slotColor) {
        if (kilt$askingForHighlight) {
            kilt$askedHighlight = slotColor;
            return;
        }

        AbstractContainerScreenInjection.kilt$slotColor.set(slotColor);
        // this is called: workarounds.
        AbstractContainerScreenAccessor.invokeRenderSlotHighlight(guiGraphics, x, y, blitOffset);
        AbstractContainerScreenInjection.kilt$slotColor.set(defaultSlotColor);
    }

    @ModifyExpressionValue(method = "renderSlotHighlight", at = @At(value = "CONSTANT", target = "Lnet/minecraft/client/gui/GuiGraphics;fillGradient(Lnet/minecraft/client/renderer/RenderType;IIIIIII)V", args = "intValue=-2130706433"))
    private static int kilt$useCustomSlotColor(int original) {
        if (original != AbstractContainerScreenInjection.defaultSlotColor)
            return original;

        return AbstractContainerScreenInjection.kilt$slotColor.get();
    }

    protected void renderSlotHighlight(GuiGraphics guiGraphics, Slot slot, int mouseX, int mouseY, float partialTick) {
        if (slot.isHighlightable()) {
            renderSlotHighlight(guiGraphics, slot.x, slot.y, 0, this.getSlotColor(slot.index));
        }
    }

    @WrapOperation(method = "renderTooltip", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;renderTooltip(Lnet/minecraft/client/gui/Font;Ljava/util/List;Ljava/util/Optional;II)V"))
    private void kilt$wrapTooltipRenderWithStack(GuiGraphics instance, Font font, List<Component> tooltipLines, Optional<TooltipComponent> visualTooltipComponent, int mouseX, int mouseY, Operation<Void> original, @Local ItemStack stack) {
        if (OpenHandler.isOpen()) {
            instance.renderTooltip(font, tooltipLines, visualTooltipComponent, stack, mouseX, mouseY);
            return;
        }

        instance.kilt$setTooltipStack(stack);
        original.call(instance, font, tooltipLines, visualTooltipComponent, mouseX, mouseY);
        instance.kilt$setTooltipStack(ItemStack.EMPTY);
    }

    @Inject(method = "renderFloatingItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;renderItemDecorations(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;IILjava/lang/String;)V"))
    public void kilt$getItemFont(GuiGraphics guiGraphics, ItemStack stack, int x, int y, String text, CallbackInfo ci, @Share("font") LocalRef<Font> font) {
        font.set(IClientItemExtensions.of(stack).getFont(stack, IClientItemExtensions.FontContext.ITEM_COUNT));

        if (font.get() == null)
            font.set(this.font);
    }

    @ModifyArg(method = "renderFloatingItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;renderItemDecorations(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;IILjava/lang/String;)V"))
    public Font kilt$useForgeItemFont(Font oldFont, @Share("font") LocalRef<Font> newFont) {
        return newFont.get();
    }

    @Inject(method = "renderSlot", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/inventory/Slot;isFake()Z"), cancellable = true)
    private void kilt$tryRenderSlotContents(GuiGraphics guiGraphics, Slot slot, CallbackInfo ci, @Local String s, @Local(ordinal = 0) ItemStack stack) {
        if (KiltHelper.INSTANCE.hasMethodOverride(this.getClass(), AbstractContainerScreen.class, "renderSlotContents", GuiGraphics.class, ItemStack.class, Slot.class, String.class)) {
            this.renderSlotContents(guiGraphics, stack, slot, s);
            guiGraphics.pose().popPose();
            ci.cancel();
        }
    }

    protected void renderSlotContents(GuiGraphics guiGraphics, ItemStack stack, Slot slot, @Nullable String countString) {
        int k = slot.x + slot.y * this.imageWidth;
        if (slot.isFake()) {
            guiGraphics.renderFakeItem(stack, slot.x, slot.y, k);
        } else {
            guiGraphics.renderItem(stack, slot.x, slot.y, k);
        }

        guiGraphics.renderItemDecorations(this.font, stack, slot.x, slot.y, countString);
    }

    @WrapOperation(method = {"keyPressed", "checkHotbarKeyPressed"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/KeyMapping;matches(II)Z"))
    private boolean kilt$askForModifierOfKey(KeyMapping instance, int keyCode, int scanCode, Operation<Boolean> original) {
        return original.call(instance, keyCode, scanCode) && instance.isActiveAndMatches(InputConstants.getKey(keyCode, scanCode));
    }

    @WrapOperation(method = {"mouseClicked", "mouseReleased"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/KeyMapping;matchesMouse(I)Z"))
    private boolean kilt$askForModifierOfButton(KeyMapping instance, int button, Operation<Boolean> original) {
        return original.call(instance, button) && instance.isActiveAndMatches(InputConstants.Type.MOUSE.getOrCreate(button));
    }

    @ModifyVariable(method = "mouseClicked", at = @At("STORE"), ordinal = 1)
    public boolean kilt$ensureNoSlotInEmptySpaceWhenClicked(boolean hasClicked, @Local Slot slot) {
        if (slot != null)
            return false;
        else
            return hasClicked;
    }

    @Inject(method = "mouseReleased", at = @At("HEAD"))
    public void kilt$callParentRelease(double mouseX, double mouseY, int button, CallbackInfoReturnable<Boolean> cir) {
        super.mouseReleased(mouseX, mouseY, button);
    }

    @ModifyVariable(method = "mouseReleased", at = @At("STORE"))
    public boolean kilt$ensureNoSlotInEmptySpaceWhenReleased(boolean hasClicked, @Local Slot slot) {
        if (slot != null)
            return false;
        else
            return hasClicked;
    }

    @ModifyExpressionValue(method = "mouseReleased", at = @At(value = "FIELD", target = "Lnet/minecraft/world/inventory/Slot;container:Lnet/minecraft/world/Container;", ordinal = 0))
    private Container kilt$forceContainerMatch(Container original, @Local(ordinal = 0) Slot slot) {
        return slot.container;
    }

    @Definition(id = "slot2", local = @Local(type = Slot.class, ordinal = 1))
    @Definition(id = "container", field = "Lnet/minecraft/world/inventory/Slot;container:Lnet/minecraft/world/Container;")
    @Definition(id = "slot", local = @Local(type = Slot.class, ordinal = 0))
    @Expression("slot2.container == slot.container")
    @ModifyExpressionValue(method = "mouseReleased", at = @At("MIXINEXTRAS:EXPRESSION"))
    private boolean kilt$useForgeInventoryCheck(boolean original, @Local(ordinal = 0) Slot slot, @Local(ordinal = 1) Slot slot2) {
        return original || slot.isSameInventory(slot2);
    }

    // MC-146650: Minecraft says that every key was used here, so mods never hear of one that nobody used.

    @ModifyExpressionValue(method = "keyPressed", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;checkHotbarKeyPressed(II)Z"))
    private boolean kilt$rememberHotbarKey(boolean isUsed, @Share("isKeyUsed") LocalBooleanRef isKeyUsed) {
        isKeyUsed.set(isUsed);
        return isUsed;
    }

    @Inject(method = "keyPressed", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;slotClicked(Lnet/minecraft/world/inventory/Slot;IILnet/minecraft/world/inventory/ClickType;)V"))
    private void kilt$rememberSlotKey(int keyCode, int scanCode, int modifiers, CallbackInfoReturnable<Boolean> cir, @Share("isKeyUsed") LocalBooleanRef isKeyUsed) {
        isKeyUsed.set(true);
    }

    @ModifyReturnValue(method = "keyPressed", at = @At("TAIL"))
    private boolean kilt$sayWhetherKeyIsUsed(boolean original, int keyCode, int scanCode, int modifiers, @Share("isKeyUsed") LocalBooleanRef isKeyUsed) {
        if (isKeyUsed.get())
            return original;

        // The drop key stays used without an item under the mouse, or it would drop the one in the hand.
        boolean isOverItem = this.hoveredSlot != null && this.hoveredSlot.hasItem();
        return original && !isOverItem && this.minecraft.options.keyDrop.isActiveAndMatches(InputConstants.getKey(keyCode, scanCode));
    }

    @Nullable
    public Slot getSlotUnderMouse() {
        return this.hoveredSlot;
    }

    public int getGuiLeft() {
        return this.leftPos;
    }

    public int getGuiTop() {
        return this.topPos;
    }

    public int getXSize() {
        return this.imageWidth;
    }

    public int getYSize() {
        return this.imageHeight;
    }

    protected int slotColor = -2130706433;
    public int getSlotColor(int index) {
        return slotColor;
    }

    @Override
    public void kilt$setSlotColor(int slotColor) {
        this.slotColor = slotColor;
    }
}