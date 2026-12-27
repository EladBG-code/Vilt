// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.mixin.compat.fabric_api.resource;

import net.fabricmc.fabric.impl.resource.loader.ModResourcePackUtil;
import net.minecraft.server.packs.repository.Pack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.bluspring.kilt.loader.mod.NeoForgeModOrder;

import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

@Mixin(value = ModResourcePackUtil.class, remap = false)
public abstract class ModResourcePackUtilMixin {
    // Fabric adds the packs of the mods by name. In NeoForge they come in the order of the mods, and a mod that changes
    // the files of another one counts on coming after it.
    @Inject(method = "refreshAutoEnabledPacks", at = @At("TAIL"))
    private static void kilt$orderNeoForgePacks(List<Pack> enabledProfiles, Map<String, Pack> allProfiles, CallbackInfo ci) {
        Map<String, Integer> places = NeoForgeModOrder.findPackPlaces();
        Iterator<Pack> sorted = enabledProfiles.stream()
            .filter(pack -> places.containsKey(pack.getId()))
            .sorted(Comparator.comparing(pack -> places.get(pack.getId())))
            .toList().iterator();

        // All other packs keep their places.
        enabledProfiles.replaceAll(pack -> places.containsKey(pack.getId()) ? sorted.next() : pack);
    }
}
