// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injections.data.loot;

import net.minecraft.data.loot.LootTableProvider;
import xyz.bluspring.kilt.processor.FabricInjectedInterface;

import java.util.List;

@FabricInjectedInterface(LootTableProvider.class)
public interface LootTableProviderInjection {
    default List<LootTableProvider.SubProviderEntry> getTables() {
        throw new IllegalStateException();
    }
}
