// TRACKED HASH: 9169c1a016aa79fe41a22e24efb28b87a97545d4
// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.client.gui.screens.inventory;

import java.util.ArrayList;
import java.util.List;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.systems.RenderSystem;
import net.neoforged.neoforge.client.CreativeModeTabSearchRegistry;
import net.neoforged.neoforge.client.gui.CreativeTabsScreenPage;
import net.neoforged.neoforge.common.CreativeModeTabRegistry;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.bluspring.kilt.injections.client.gui.screens.inventory.CreativeModeInventoryScreenInjection;
import xyz.bluspring.kilt.injections.world.inventory.SlotInjection;
import xyz.bluspring.kilt.injections.world.item.CreativeModeTabInjection;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.EffectRenderingInventoryScreen;
import net.minecraft.client.multiplayer.SessionSearchTrees;
import net.minecraft.client.searchtree.SearchTree;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;

import net.fabricmc.fabric.api.client.itemgroup.v1.FabricCreativeInventoryScreen;

@Mixin(value = CreativeModeInventoryScreen.class)
public abstract class CreativeModeInventoryScreenInject extends EffectRenderingInventoryScreen<CreativeModeInventoryScreen.ItemPickerMenu> implements CreativeModeInventoryScreenInjection {
    @Shadow @Final private static ResourceLocation SCROLLER_SPRITE;
    @Shadow @Final private static ResourceLocation SCROLLER_DISABLED_SPRITE;
    @Shadow private static CreativeModeTab selectedTab;
    @Shadow private EditBox searchBox;

    // i was hoping to not have to implement this but fuck's sake I guess I do.
    private final List<CreativeTabsScreenPage> pages = new ArrayList<>();
    private CreativeTabsScreenPage currentPage = new CreativeTabsScreenPage(new ArrayList<>());

    public CreativeModeInventoryScreenInject(CreativeModeInventoryScreen.ItemPickerMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Inject(method = "tryRebuildTabContents", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/SessionSearchTrees;updateCreativeTags(Ljava/util/List;)V", shift = At.Shift.AFTER))
    private void kilt$loadCreativeTabs(SessionSearchTrees searchTrees, FeatureFlagSet enabledFeatures, boolean hasPermissions, HolderLookup.Provider registries, CallbackInfoReturnable<Boolean> cir) {
        CreativeModeTabs.allTabs().stream().filter(CreativeModeTabInjection::hasSearchBar).forEach(tab -> {
            List<ItemStack> list = List.copyOf(tab.getDisplayItems());
            searchTrees.updateCreativeTooltips(registries, list, CreativeModeTabSearchRegistry.getNameSearchKey(tab));
            searchTrees.updateCreativeTags(list, CreativeModeTabSearchRegistry.getTagSearchKey(tab));
        });
    }

    @WrapOperation(method = {"refreshCurrentTabContents", "charTyped", "keyPressed", }, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/CreativeModeTab;getType()Lnet/minecraft/world/item/CreativeModeTab$Type;"))
    private CreativeModeTab.Type kilt$useSearchBarCheck(CreativeModeTab instance, Operation<CreativeModeTab.Type> original) {
        if (instance.hasSearchBar())
            return CreativeModeTab.Type.SEARCH;
        else
            return original.call(instance);
    }

    @WrapOperation(method = "selectTab", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/CreativeModeTab;getType()Lnet/minecraft/world/item/CreativeModeTab$Type;", ordinal = 4))
    private CreativeModeTab.Type kilt$useSearchBarCheck4(CreativeModeTab instance, Operation<CreativeModeTab.Type> original) {
        if (instance.hasSearchBar())
            return CreativeModeTab.Type.SEARCH;
        else
            return original.call(instance);
    }

    @WrapOperation(method = "getTooltipFromContainerItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/CreativeModeTab;getType()Lnet/minecraft/world/item/CreativeModeTab$Type;", ordinal = 1))
    private CreativeModeTab.Type kilt$useSearchBarCheck5(CreativeModeTab instance, Operation<CreativeModeTab.Type> original) {
        if (instance.hasSearchBar())
            return CreativeModeTab.Type.SEARCH;
        else
            return original.call(instance);
    }

    @WrapOperation(method = "getTooltipFromContainerItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/CreativeModeTab;getType()Lnet/minecraft/world/item/CreativeModeTab$Type;", ordinal = 2))
    private CreativeModeTab.Type kilt$useSearchBarCheck6(CreativeModeTab instance, Operation<CreativeModeTab.Type> original) {
        if (instance.hasSearchBar())
            return CreativeModeTab.Type.SEARCH;
        else
            return original.call(instance);
    }

    @Inject(method = "refreshSearchResults", at = @At("HEAD"), cancellable = true)
    private void kilt$disableSearchRefreshIfNoBar(CallbackInfo ci) {
        if (!selectedTab.hasSearchBar()) {
            ci.cancel();
        }
    }

    @WrapOperation(method = "refreshSearchResults", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/SessionSearchTrees;creativeTagSearch()Lnet/minecraft/client/searchtree/SearchTree;"))
    private SearchTree<ItemStack> kilt$useForgeTagSearch(SessionSearchTrees instance, Operation<SearchTree<ItemStack>> original) {
        var key = CreativeModeTabSearchRegistry.getTagSearchKey(selectedTab);

        if (key == null || key == SessionSearchTrees.CREATIVE_TAGS)
            return original.call(instance);

        return instance.creativeTagSearch(key);
    }

    @WrapOperation(method = "refreshSearchResults", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/SessionSearchTrees;creativeNameSearch()Lnet/minecraft/client/searchtree/SearchTree;"))
    private SearchTree<ItemStack> kilt$useForgeNameSearch(SessionSearchTrees instance, Operation<SearchTree<ItemStack>> original) {
        var key = CreativeModeTabSearchRegistry.getNameSearchKey(selectedTab);

        if (key == null || key == SessionSearchTrees.CREATIVE_NAMES)
            return original.call(instance);

        return instance.creativeNameSearch(key);
    }

    @Inject(method = "renderLabels", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)I", shift = At.Shift.BEFORE))
    private void kilt$disableBlendOnLabels(GuiGraphics guiGraphics, int mouseX, int mouseY, CallbackInfo ci) {
        RenderSystem.disableBlend();
    }

    @ModifyExpressionValue(method = "renderLabels", at = @At(value = "CONSTANT", args = "intValue=4210752"))
    private int kilt$useSelectedTabLabelColor(int constant) {
        if (selectedTab.getLabelColor() == CreativeModeTabInjection.kilt$DEFAULT_LABEL_COLOR)
            return constant;

        return selectedTab.getLabelColor();
    }

    @Inject(method = "selectTab", at = @At(value = "INVOKE", target = "Ljava/util/Set;clear()V", ordinal = 0))
    private void kilt$selectTabSlotColor(CreativeModeTab tab, CallbackInfo ci) {
        this.kilt$setSlotColor(tab.getSlotColor());
    }

    @Inject(method = "selectTab", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/CreativeModeInventoryScreen;refreshSearchResults()V", shift = At.Shift.BEFORE))
    private void kilt$setSearchBoxInfo(CreativeModeTab tab, CallbackInfo ci) {
        this.searchBox.setWidth(selectedTab.getSearchBarWidth());
        this.searchBox.setX(this.leftPos + (82 + 89) - this.searchBox.getWidth());
    }

    @ModifyArg(method = "renderBg", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lnet/minecraft/resources/ResourceLocation;IIII)V"))
    private ResourceLocation kilt$useScrollerOfTab(ResourceLocation original) {
        var sprite = selectedTab.getScrollerSprite();
        return sprite.equals(SCROLLER_SPRITE) || sprite.equals(SCROLLER_DISABLED_SPRITE) ? original : sprite;
    }

    @Override
    public CreativeTabsScreenPage getCurrentPage() {
        return currentPage;
    }

    @Override
    public void setCurrentPage(CreativeTabsScreenPage currentPage) {
        this.currentPage = currentPage;

        // Fabric API is the one that shows the pages.
        int page = this.pages.indexOf(currentPage);
        if (page >= 0)
            ((FabricCreativeInventoryScreen) this).switchToPage(page);
    }

    @Override
    public void kilt$updatePages(boolean opened) {
        var screen = (FabricCreativeInventoryScreen) this;

        if (opened) {
            this.pages.clear();

            for (int page = 0; page < screen.getPageCount(); page++) {
                // The page adds those that are on every page, such as the search, by itself.
                this.pages.add(new CreativeTabsScreenPage(screen.getItemGroupsOnPage(page).stream().filter(tab -> !CreativeModeTabRegistry.getDefaultTabs().contains(tab)).toList()));
            }
        }

        int page = screen.getCurrentPage();
        this.currentPage = page < this.pages.size() ? this.pages.get(page) : new CreativeTabsScreenPage(new ArrayList<>());
    }

    @Mixin(targets = "net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen$SlotWrapper")
    public static class SlotWrapperInject implements SlotInjection {
        @Shadow @Final
        Slot target;

        @Override
        public int getSlotIndex() {
            return this.target.getSlotIndex();
        }

        @Override
        public boolean isSameInventory(Slot other) {
            return ((SlotInjection) this.target).isSameInventory(other);
        }

        @Override
        public Slot setBackground(ResourceLocation atlas, ResourceLocation sprite) {
            this.target.setBackground(atlas, sprite);
            return (Slot) (Object) this;
        }
    }
}
