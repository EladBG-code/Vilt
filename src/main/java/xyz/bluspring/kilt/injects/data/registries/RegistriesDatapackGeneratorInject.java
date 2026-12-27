// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.data.registries;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Stream;

import com.google.gson.JsonElement;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.Encoder;
import net.neoforged.neoforge.common.conditions.ConditionalOps;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.common.conditions.WithConditions;
import net.neoforged.neoforge.registries.DataPackRegistriesHooks;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import xyz.bluspring.kilt.helpers.mixin.CreateInitializer;
import xyz.bluspring.kilt.injections.data.registries.RegistriesDatapackGeneratorInjection;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.PackOutput;
import net.minecraft.data.registries.RegistriesDatapackGenerator;
import net.minecraft.resources.RegistryDataLoader;
import net.minecraft.resources.ResourceKey;

@Mixin(RegistriesDatapackGenerator.class)
public abstract class RegistriesDatapackGeneratorInject implements RegistriesDatapackGeneratorInjection {
    @Shadow
    private static <E> CompletableFuture<?> dumpValue(Path path, CachedOutput output, DynamicOps<JsonElement> ops, Encoder<E> encoder, E value) {
        throw new UnsupportedOperationException("Implemented via mixin");
    }

    private Predicate<String> namespacePredicate = namespace -> true;
    private Map<ResourceKey<?>, List<ICondition>> conditions = Map.of();

    public RegistriesDatapackGeneratorInject(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
    }

    @CreateInitializer
    public RegistriesDatapackGeneratorInject(PackOutput output, CompletableFuture<HolderLookup.Provider> registries, @Nullable Set<String> modIds) {
        this(output, registries, modIds, Map.of());
    }

    @CreateInitializer
    public RegistriesDatapackGeneratorInject(PackOutput output, CompletableFuture<HolderLookup.Provider> registries, @Nullable Set<String> modIds, Map<ResourceKey<?>, List<ICondition>> conditions) {
        this(output, registries);
        this.kilt$setEntriesToWrite(modIds, conditions);
    }

    @Override
    public void kilt$setEntriesToWrite(@Nullable Set<String> modIds, Map<ResourceKey<?>, List<ICondition>> conditions) {
        this.namespacePredicate = modIds == null ? namespace -> true : modIds::contains;
        this.conditions = conditions;
    }

    @WrapOperation(method = "method_46814", at = @At(value = "INVOKE", target = "Ljava/util/List;stream()Ljava/util/stream/Stream;"))
    private Stream<RegistryDataLoader.RegistryData<?>> kilt$writeRegistriesOfMods(List<RegistryDataLoader.RegistryData<?>> registries, Operation<Stream<RegistryDataLoader.RegistryData<?>>> original) {
        return DataPackRegistriesHooks.getDataPackRegistriesWithDimensions();
    }

    @WrapOperation(method = "method_46813", at = @At(value = "INVOKE", target = "Ljava/util/stream/Stream;map(Ljava/util/function/Function;)Ljava/util/stream/Stream;"))
    private <T> Stream<CompletableFuture<?>> kilt$writeEntriesWithConditions(
        Stream<Holder.Reference<T>> entries, Function<Holder.Reference<T>, CompletableFuture<?>> write, Operation<Stream<CompletableFuture<?>>> original,
        @Local(argsOnly = true) CachedOutput output, @Local(argsOnly = true) DynamicOps<JsonElement> ops, @Local(argsOnly = true) RegistryDataLoader.RegistryData<T> registry, @Local PackOutput.PathProvider paths
    ) {
        var conditionalCodec = ConditionalOps.createConditionalCodecWithConditions(registry.elementCodec());
        Function<Holder.Reference<T>, CompletableFuture<?>> writeWithConditions = entry -> {
            var entryConditions = this.conditions.getOrDefault(entry.key(), List.of());

            return entryConditions.isEmpty() ? write.apply(entry) :
                dumpValue(paths.json(entry.key().location()), output, ops, conditionalCodec, Optional.of(new WithConditions<>(entryConditions, entry.value())));
        };

        return original.call(entries.filter(entry -> this.namespacePredicate.test(entry.key().location().getNamespace())), writeWithConditions);
    }
}
