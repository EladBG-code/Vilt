// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injections.client.gui.screens.inventory;

import java.util.List;

import net.minecraft.world.item.CreativeModeTab;
import net.neoforged.neoforge.client.gui.CreativeTabsScreenPage;
import xyz.bluspring.kilt.util.KiltHelper;

public interface CreativeModeInventoryScreenInjection {
    default CreativeTabsScreenPage getCurrentPage() {
        throw KiltHelper.createMixinException(CreativeModeInventoryScreenInjection.class, "getCurrentPage");
    }

    default void setCurrentPage(CreativeTabsScreenPage currentPage) {
        throw KiltHelper.createMixinException(CreativeModeInventoryScreenInjection.class, "setCurrentPage");
    }

    /** Whether the tab is in the list that NeoForge fills the pages from, after mods changed that list. */
    default boolean kilt$isListed(CreativeModeTab tab) {
        throw KiltHelper.createMixinException(CreativeModeInventoryScreenInjection.class, "kilt$isListed");
    }

    default List<CreativeTabsScreenPage> kilt$pages() {
        throw KiltHelper.createMixinException(CreativeModeInventoryScreenInjection.class, "kilt$pages");
    }
}
