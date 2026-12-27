// TRACKED HASH: ea137127081f8e3b35dd94c07fdca929038853ea
// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.data.recipes;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.serialization.Codec;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.common.conditions.WithConditions;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import xyz.bluspring.kilt.injections.advancements.AdvancementInjection;
import xyz.bluspring.kilt.injections.data.recipes.RecipeProviderInjection;
import xyz.bluspring.kilt.injections.world.item.crafting.RecipeInjection;

import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Recipe;

@Mixin(RecipeProvider.class)
public abstract class RecipeProviderInject implements RecipeProviderInjection {
    @Shadow public PackOutput.PathProvider advancementPathProvider;

    @WrapOperation(method = "run(Lnet/minecraft/data/CachedOutput;Lnet/minecraft/core/HolderLookup$Provider;)Ljava/util/concurrent/CompletableFuture;", at = @At(value = "INVOKE", target = "Lnet/minecraft/data/recipes/RecipeProvider;buildRecipes(Lnet/minecraft/data/recipes/RecipeOutput;)V"))
    private void kilt$buildRecipesWithRegistries(RecipeProvider instance, RecipeOutput output, Operation<Void> original, @Local(argsOnly = true) HolderLookup.Provider registries) {
        this.buildRecipes(output, registries);
    }

    protected void buildRecipes(RecipeOutput output, HolderLookup.Provider registries) {
        this.buildRecipes(output);
    }

    /**
     * @author EladBG
     * @reason In the game this method has no body. NeoForge gave it an empty one, for the mods that only have the one above.
     */
    @Overwrite
    protected void buildRecipes(RecipeOutput output) {
    }

    @WrapOperation(method = "buildAdvancement(Lnet/minecraft/data/CachedOutput;Lnet/minecraft/core/HolderLookup$Provider;Lnet/minecraft/advancements/AdvancementHolder;)Ljava/util/concurrent/CompletableFuture;", at = @At(value = "INVOKE", target = "Lnet/minecraft/data/DataProvider;saveStable(Lnet/minecraft/data/CachedOutput;Lnet/minecraft/core/HolderLookup$Provider;Lcom/mojang/serialization/Codec;Ljava/lang/Object;Ljava/nio/file/Path;)Ljava/util/concurrent/CompletableFuture;"))
    private CompletableFuture<?> kilt$buildAdvancementWithConditions(CachedOutput output, HolderLookup.Provider provider, Codec<?> codec, Object advancement, Path path, Operation<CompletableFuture<?>> original, @Local(argsOnly = true) AdvancementHolder holder) {
        return this.buildAdvancement(output, provider, holder, new ICondition[0]);
    }

    @Override
    public @Nullable CompletableFuture<?> buildAdvancement(CachedOutput output, HolderLookup.Provider provider, AdvancementHolder holder, ICondition... conditions) {
        return DataProvider.saveStable(output, provider, AdvancementInjection.CONDITIONAL_CODEC, Optional.of(new WithConditions<>(holder.value(), conditions)), this.advancementPathProvider.json(holder.id()));
    }

    // Vilt: this is the output that writes the recipes. NeoForge writes their conditions too.
    @Mixin(targets = "net/minecraft/data/recipes/RecipeProvider$1")
    public static abstract class FileOutputInject implements RecipeOutput {
        @Shadow @Final private Set<ResourceLocation> val$allRecipes;
        @Shadow @Final private List<CompletableFuture<?>> val$tasks;
        @Shadow @Final private CachedOutput val$cache;
        @Shadow @Final private HolderLookup.Provider val$registries;
        @Shadow @Final private RecipeProvider field_46148;

        @Override
        public void accept(ResourceLocation id, Recipe<?> recipe, @Nullable AdvancementHolder advancement, ICondition... conditions) {
            if (conditions.length == 0) {
                this.accept(id, recipe, advancement);
                return;
            }

            if (!this.val$allRecipes.add(id))
                throw new IllegalStateException("Duplicate recipe " + id);

            this.val$tasks.add(DataProvider.saveStable(this.val$cache, this.val$registries, RecipeInjection.CONDITIONAL_CODEC, Optional.of(new WithConditions<>(recipe, conditions)), this.field_46148.recipePathProvider.json(id)));

            if (advancement != null)
                this.val$tasks.add(DataProvider.saveStable(this.val$cache, this.val$registries, AdvancementInjection.CONDITIONAL_CODEC, Optional.of(new WithConditions<>(advancement.value(), conditions)), this.field_46148.advancementPathProvider.json(advancement.id())));
        }
    }
}
