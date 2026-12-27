// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.mixin.workarounds.data_generation;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.common.data.DatapackBuiltinEntriesProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.bluspring.kilt.injections.data.registries.RegistriesDatapackGeneratorInjection;

import net.minecraft.core.RegistrySetBuilder;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceKey;

/**
 * NeoForge hands these two on to the game's class. Kilt compiles NeoForge against the game's own class, which can't take
 * them, and dropped them, so a mod's provider wrote the entries of the game and of all other mods too.
 */
@Mixin(DatapackBuiltinEntriesProvider.class)
public abstract class DatapackBuiltinEntriesProviderMixin {
    @Inject(method = "<init>(Lnet/minecraft/data/PackOutput;Ljava/util/concurrent/CompletableFuture;Ljava/util/Map;Ljava/util/Set;)V", at = @At("TAIL"))
    private void kilt$writeOnlyEntriesOfMods(PackOutput output, CompletableFuture<RegistrySetBuilder.PatchedRegistries> registries, Map<ResourceKey<?>, List<ICondition>> conditions, Set<String> modIds, CallbackInfo ci) {
        ((RegistriesDatapackGeneratorInjection) this).kilt$setEntriesToWrite(modIds, conditions);
    }
}
