// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.mixin.compat.fabric_api;

import java.util.ArrayList;
import java.util.List;

import com.bawnorton.mixinsquared.TargetHandler;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.neoforged.neoforge.client.gui.CreativeTabsScreenPage;
import net.neoforged.neoforge.common.CreativeModeTabRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.bluspring.kilt.injections.client.gui.screens.inventory.CreativeModeInventoryScreenInjection;

import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.item.CreativeModeTab;

import net.fabricmc.fabric.api.client.itemgroup.v1.FabricCreativeInventoryScreen;

/** Fabric API turns the pages of the creative inventory. NeoForge mods read and turn them through NeoForge's own fields and methods. */
@Mixin(value = CreativeModeInventoryScreen.class, priority = 1050)
public abstract class CreativeModeInventoryScreenMixin implements CreativeModeInventoryScreenInjection {
    @Unique private boolean kilt$isUpdatingPages;

    @SuppressWarnings({"InvalidMemberReference", "MixinAnnotationTarget"})
    @TargetHandler(mixin = "net.fabricmc.fabric.mixin.itemgroup.client.CreativeInventoryScreenMixin", name = "updateSelection")
    @Inject(method = "@MixinSquared:Handler", at = @At("TAIL"))
    private void kilt$fabric_api$updateCurrentPage(CallbackInfo ci) {
        this.kilt$fabric_api$showPage();
    }

    @SuppressWarnings({"MixinAnnotationTarget", "InvalidMemberReference"})
    @TargetHandler(mixin = "net.fabricmc.fabric.mixin.itemgroup.client.CreativeInventoryScreenMixin", name = "init", prefix = "handler")
    @Inject(method = "@MixinSquared:Handler", at = @At("TAIL"))
    private void kilt$fabric_api$initCurrentPage(CallbackInfo ci) {
        this.kilt$fabric_api$updatePages();
    }

    @SuppressWarnings({"MixinAnnotationTarget", "InvalidMemberReference"})
    @TargetHandler(mixin = "net.fabricmc.fabric.mixin.itemgroup.client.CreativeInventoryScreenMixin", name = "isGroupVisible")
    @ModifyReturnValue(method = "@MixinSquared:Handler", at = @At("RETURN"))
    private boolean kilt$fabric_api$leaveOutTab(boolean original, CreativeModeTab tab) {
        return original && this.kilt$isListed(tab);
    }

    @WrapMethod(method = "setCurrentPage")
    private void kilt$fabric_api$turnPage(CreativeTabsScreenPage currentPage, Operation<Void> original) {
        original.call(currentPage);

        int page = this.kilt$pages().indexOf(currentPage);
        if (page != -1 && !this.kilt$isUpdatingPages)
            ((FabricCreativeInventoryScreen) this).switchToPage(page);
    }

    @Unique
    private void kilt$fabric_api$updatePages() {
        FabricCreativeInventoryScreen screen = (FabricCreativeInventoryScreen) this;
        List<CreativeTabsScreenPage> pages = this.kilt$pages();
        pages.clear();

        for (int page = 0; page < screen.getPageCount(); page++) {
            pages.add(kilt$fabric_api$createPage(screen, page));
        }

        this.kilt$fabric_api$showPage();
    }

    /** The pages themselves stay the same ones until the screen is opened again, so a mod can compare them. */
    @Unique
    private void kilt$fabric_api$showPage() {
        FabricCreativeInventoryScreen screen = (FabricCreativeInventoryScreen) this;
        List<CreativeTabsScreenPage> pages = this.kilt$pages();

        this.kilt$isUpdatingPages = true;
        int page = screen.getCurrentPage();
        this.setCurrentPage(page < pages.size() ? pages.get(page) : kilt$fabric_api$createPage(screen, page));
        this.kilt$isUpdatingPages = false;
    }

    /** NeoForge adds the tabs that are on every page (search, inventory ...) itself. */
    @Unique
    private static CreativeTabsScreenPage kilt$fabric_api$createPage(FabricCreativeInventoryScreen screen, int page) {
        List<CreativeModeTab> tabs = new ArrayList<>(screen.getItemGroupsOnPage(page));
        tabs.removeAll(CreativeModeTabRegistry.getDefaultTabs());
        tabs.removeIf(tab -> !((CreativeModeInventoryScreenInjection) screen).kilt$isListed(tab));
        return new CreativeTabsScreenPage(tabs);
    }
}
