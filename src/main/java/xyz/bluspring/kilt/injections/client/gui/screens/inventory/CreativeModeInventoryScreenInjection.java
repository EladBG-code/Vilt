// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injections.client.gui.screens.inventory;

import net.neoforged.neoforge.client.gui.CreativeTabsScreenPage;
import xyz.bluspring.kilt.util.KiltHelper;

public interface CreativeModeInventoryScreenInjection {
    default CreativeTabsScreenPage getCurrentPage() {
        throw KiltHelper.createMixinException(CreativeModeInventoryScreenInjection.class, "getCurrentPage");
    }

    default void setCurrentPage(CreativeTabsScreenPage currentPage) {
        throw KiltHelper.createMixinException(CreativeModeInventoryScreenInjection.class, "setCurrentPage");
    }

    /** Takes over the pages of Fabric API when the screen was opened, and else only which of them is shown. */
    default void kilt$updatePages(boolean opened) {
        throw KiltHelper.createMixinException(CreativeModeInventoryScreenInjection.class, "kilt$updatePages");
    }
}
