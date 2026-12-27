// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.helpers;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.neoforged.neoforge.registries.datamaps.builtin.NeoForgeDataMaps;

import java.util.Map;
import java.util.Objects;

/**
 * NeoForge has a data map in place of Minecraft's list of fuels, and data packs can change that. Fabric mods still write into the
 * list, also about things that are in the data map. So the list decides where it says something other than Minecraft does, and the
 * data map everywhere else.
 */
public final class FurnaceFuels {
    private static volatile Map<Item, Integer> minecraftsOwn = Map.of();

    private FurnaceFuels() {}

    /** Keeps the list as Minecraft wrote it, before any mod has changed it. */
    public static void remember(Map<Item, Integer> fuels) {
        minecraftsOwn = Map.copyOf(fuels);
    }

    public static int getBurnTime(Item item) {
        var listed = AbstractFurnaceBlockEntity.getFuel().get(item);
        var dataMap = BuiltInRegistries.ITEM.getDataMap(NeoForgeDataMaps.FURNACE_FUELS);

        // It is empty before a world is loaded, and while playing on a server without NeoForge
        if (dataMap.isEmpty() || !Objects.equals(listed, minecraftsOwn.get(item))) {
            return listed == null ? 0 : listed;
        }

        var fuel = dataMap.get(item.builtInRegistryHolder().key());
        return fuel == null ? 0 : fuel.burnTime();
    }
}
