// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.workarounds;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroupEntries;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import xyz.bluspring.kilt.Kilt;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Items that a NeoForge mod puts next to an item that is not in the creative tab.
 * <p>
 * NeoForge stops the game over this. Next to Fabric mods it is nothing unusual: they fill the tabs after NeoForge's event, and some of them
 * keep items out of the tabs. So the item waits until the Fabric mods are done. Then it goes next to the item it asked for, or to the end of
 * the tab if that one never came.
 */
public final class LateTabEntries {
    private static final ResourceLocation PHASE = ResourceLocation.fromNamespaceAndPath(Kilt.MOD_ID, "late_tab_entries");
    private static final Map<CreativeModeTab, List<LateEntry>> WAITING = new ConcurrentHashMap<>();

    static {
        ItemGroupEvents.MODIFY_ENTRIES_ALL.addPhaseOrdering(Event.DEFAULT_PHASE, PHASE);
        ItemGroupEvents.MODIFY_ENTRIES_ALL.register(PHASE, LateTabEntries::place);
    }

    private LateTabEntries() {
    }

    /** Called when the tab is filled anew, so that nothing is left from a time that an error cut short. */
    public static void clear(CreativeModeTab tab) {
        WAITING.remove(tab);
    }

    public static void add(CreativeModeTab tab, ItemStack neighbour, ItemStack stack, CreativeModeTab.TabVisibility visibility, boolean after) {
        WAITING.computeIfAbsent(tab, key -> new ArrayList<>()).add(new LateEntry(neighbour, stack, visibility, after));
    }

    private static void place(CreativeModeTab tab, FabricItemGroupEntries entries) {
        var waiting = WAITING.remove(tab);
        if (waiting == null)
            return;

        // In the order they came, because an item can wait for one that waits itself.
        for (var late : waiting) {
            if (late.after)
                entries.addAfter(late.neighbour, List.of(late.stack), late.visibility);
            else
                entries.addBefore(late.neighbour, List.of(late.stack), late.visibility);
        }
    }

    private record LateEntry(ItemStack neighbour, ItemStack stack, CreativeModeTab.TabVisibility visibility, boolean after) {
    }
}
