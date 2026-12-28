// Changed for Vilt, 28 December 2026.
package xyz.bluspring.kilt.injects.world.entity.npc;

import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.neoforge.registries.datamaps.builtin.BiomeVillagerType;
import net.neoforged.neoforge.registries.datamaps.builtin.NeoForgeDataMaps;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.bluspring.kilt.helpers.mixin.CreateStatic;

import java.util.Map;

@Mixin(VillagerType.class)
public abstract class VillagerTypeInject {
    @Shadow @Final public static Map<ResourceKey<Biome>, VillagerType> BY_BIOME;

    @CreateStatic
    private static void registerBiomeType(ResourceKey<Biome> biomeKey, VillagerType villagerType) {
        BY_BIOME.put(biomeKey, villagerType);
    }

    @Inject(method = "byBiome", at = @At("HEAD"), cancellable = true)
    private static void kilt$askDataMap(Holder<Biome> biome, CallbackInfoReturnable<VillagerType> cir) {
        BiomeVillagerType villagerType = biome.getData(NeoForgeDataMaps.VILLAGER_TYPES);

        if (villagerType != null)
            cir.setReturnValue(villagerType.type());
    }
}
