// TRACKED HASH: c0624f2fffa8e1e7c7a62d163e82c80147683857
// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.data.loot;

import com.google.common.collect.Sets;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.Holder;
import net.minecraft.core.WritableRegistry;
import net.minecraft.data.loot.LootTableProvider;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.loot.*;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import xyz.bluspring.kilt.injections.data.loot.LootTableProviderInjection;

import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

@Mixin(LootTableProvider.class)
public class LootTableProviderInject implements LootTableProviderInjection {
    @Shadow @Final private List<LootTableProvider.SubProviderEntry> subProviders;
    @Shadow @Final private Set<ResourceKey<LootTable>> requiredTables;

    @ModifyExpressionValue(method = "run(Lnet/minecraft/data/CachedOutput;Lnet/minecraft/core/HolderLookup$Provider;)Ljava/util/concurrent/CompletableFuture;", at = @At(value = "FIELD", target = "Lnet/minecraft/data/loot/LootTableProvider;subProviders:Ljava/util/List;", opcode = Opcodes.GETFIELD))
    private List<LootTableProvider.SubProviderEntry> kilt$useTables(List<LootTableProvider.SubProviderEntry> original) {
        return this.getTables();
    }

    @Override
    public List<LootTableProvider.SubProviderEntry> getTables() {
        return this.subProviders;
    }

    // Vilt: NeoForge moved both checks that the game makes here into a method that mods change.
    @WrapOperation(method = "run(Lnet/minecraft/data/CachedOutput;Lnet/minecraft/core/HolderLookup$Provider;)Ljava/util/concurrent/CompletableFuture;", at = @At(value = "INVOKE", target = "Lcom/google/common/collect/Sets;difference(Ljava/util/Set;Ljava/util/Set;)Lcom/google/common/collect/Sets$SetView;"))
    private Sets.SetView<?> kilt$validateTables(Set<?> requiredTables, Set<?> tables, Operation<Sets.SetView<?>> original, @Local WritableRegistry<LootTable> registry, @Local ValidationContext context, @Local ProblemReporter.Collector problems) {
        this.validate(registry, context, problems);
        return original.call(Set.of(), Set.of());
    }

    @WrapOperation(method = "run(Lnet/minecraft/data/CachedOutput;Lnet/minecraft/core/HolderLookup$Provider;)Ljava/util/concurrent/CompletableFuture;", at = @At(value = "INVOKE", target = "Lnet/minecraft/core/WritableRegistry;holders()Ljava/util/stream/Stream;"))
    private Stream<Holder.Reference<LootTable>> kilt$tablesAreValidated(WritableRegistry<LootTable> registry, Operation<Stream<Holder.Reference<LootTable>>> original) {
        return Stream.empty();
    }

    protected void validate(WritableRegistry<LootTable> registry, ValidationContext context, ProblemReporter.Collector problems) {
        for (ResourceKey<LootTable> table : Sets.difference(this.requiredTables, registry.registryKeySet())) {
            problems.report("Missing built-in table: " + table.location());
        }

        registry.holders().forEach(holder -> holder.value().validate(context.setParams(holder.value().getParamSet()).enterElement("{" + holder.key().location() + "}", holder.key())));
    }
}
