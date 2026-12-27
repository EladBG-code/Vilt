// Changed for Vilt, 28 December 2026.
package xyz.bluspring.kilt.injects.world.item.crafting;

import java.util.Optional;
import java.util.function.Function;

import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableMultimap;
import com.google.gson.Gson;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.serialization.DataResult;
import net.neoforged.neoforge.common.conditions.WithConditions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import xyz.bluspring.kilt.helpers.mixin.CreateStatic;
import xyz.bluspring.kilt.helpers.mixin.OpenHandler;
import xyz.bluspring.kilt.workarounds.ContextAwareReloadListenerWorkaround;

import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;

@Mixin(RecipeManager.class)
public abstract class RecipeManagerInject extends SimpleJsonResourceReloadListener implements ContextAwareReloadListenerWorkaround {
    public RecipeManagerInject(Gson gson, String directory) {
        super(gson, directory);
    }

    // Neo: parts of a recipe may have conditions of their own. Fabric API has only judged those of the whole recipe.
    @ModifyExpressionValue(method = "apply(Ljava/util/Map;Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/util/profiling/ProfilerFiller;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/core/HolderLookup$Provider;createSerializationContext(Lcom/mojang/serialization/DynamicOps;)Lnet/minecraft/resources/RegistryOps;"))
    private <T> RegistryOps<T> kilt$addConditionContext(RegistryOps<T> original) {
        return this.kilt$makeConditionalOps(original);
    }

    // Neo: a recipe comes together with its conditions. Here Fabric API has judged those before, and left out the recipes
    // that don't meet them, so there always is one.
    @WrapOperation(method = "apply(Ljava/util/Map;Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/util/profiling/ProfilerFiller;)V", at = @At(value = "INVOKE", target = "Lcom/mojang/serialization/DataResult;getOrThrow(Ljava/util/function/Function;)Ljava/lang/Object;"))
    private Object kilt$handleDecodedRecipe(DataResult<Recipe<?>> result, Function<String, RuntimeException> exception, Operation<Recipe<?>> original, @Local ResourceLocation id) {
        Recipe<?> recipe = original.call(result, exception);
        if (OpenHandler.isOpen()) {
            // Only a place for NeoForge's mods.
            Optional<WithConditions<Recipe<?>>> decoded = Optional.of(new WithConditions<>(recipe));
            decoded.ifPresentOrElse(withConditions -> {}, () -> {});
        }

        // The game itself puts the recipe where NeoForge's lambda puts it, so all that counts is what a mod has made of it in there.
        ImmutableMap.Builder<ResourceLocation, RecipeHolder<?>> byName = ImmutableMap.builder();
        lambda$apply$0(id, ImmutableMultimap.builder(), byName, new WithConditions<>(recipe));
        RecipeHolder<?> changed = byName.build().get(id);
        return changed == null ? recipe : changed.value();
    }

    @CreateStatic
    private static void lambda$apply$0(ResourceLocation id, ImmutableMultimap.Builder<RecipeType<?>, RecipeHolder<?>> byType, ImmutableMap.Builder<ResourceLocation, RecipeHolder<?>> byName, WithConditions<Recipe<?>> decoded) {
        Recipe<?> recipe = decoded.carrier();
        RecipeHolder<?> holder = new RecipeHolder<>(id, recipe);
        byType.put(recipe.getType(), holder);
        byName.put(id, holder);
    }
}
