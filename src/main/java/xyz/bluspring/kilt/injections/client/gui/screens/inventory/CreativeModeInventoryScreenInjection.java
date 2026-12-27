// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injections.client.gui.screens.inventory;

import java.util.List;

import net.neoforged.neoforge.client.gui.CreativeTabsScreenPage;
import xyz.bluspring.kilt.util.KiltHelper;

public interface CreativeModeInventoryScreenInjection {
    default CreativeTabsScreenPage getCurrentPage() {
        throw KiltHelper.createMixinException(CreativeModeInventoryScreenInjection.class, "getCurrentPage");
    }

    default void setCurrentPage(CreativeTabsScreenPage currentPage) {
        throw KiltHelper.createMixinException(CreativeModeInventoryScreenInjection.class, "setCurrentPage");
    }

    default List<CreativeTabsScreenPage> kilt$pages() {
        throw KiltHelper.createMixinException(CreativeModeInventoryScreenInjection.class, "kilt$pages");
    }
}
