// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.mixin.compat.fabric_api;

import java.util.Comparator;
import java.util.IdentityHashMap;

import com.bawnorton.mixinsquared.TargetHandler;
import net.neoforged.neoforge.common.CreativeModeTabRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import net.minecraft.core.Holder;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;

@Mixin(value = CreativeModeTabs.class, priority = 1050)
public abstract class CreativeModeTabsMixin {
    /** Fabric API sorts the tabs by name. A NeoForge mod can say which tabs its own comes before and after, and NeoForge has sorted them by that. */
    @SuppressWarnings({"InvalidMemberReference", "MixinAnnotationTarget"})
    @TargetHandler(mixin = "net.fabricmc.fabric.mixin.itemgroup.ItemGroupsMixin", name = "paginateGroups")
    @ModifyArg(method = "@MixinSquared:Handler", at = @At(value = "INVOKE", target = "Ljava/util/stream/Stream;sorted(Ljava/util/Comparator;)Ljava/util/stream/Stream;"))
    private static Comparator<Holder.Reference<CreativeModeTab>> kilt$fabric_api$sortByNeoForgesOrder(Comparator<Holder.Reference<CreativeModeTab>> byName) {
        var places = new IdentityHashMap<Object, Integer>();

        // The server can be sorting them again at this moment, and then some of them can be missing.
        for (Object tab : CreativeModeTabRegistry.getSortedCreativeModeTabs().toArray()) {
            if (tab != null)
                places.put(tab, places.size());
        }

        return Comparator.<Holder.Reference<CreativeModeTab>, Boolean>comparing(tab -> !tab.value().shouldDisplay())
            .thenComparing(tab -> places.getOrDefault(tab.value(), Integer.MAX_VALUE))
            .thenComparing(byName);
    }
}
