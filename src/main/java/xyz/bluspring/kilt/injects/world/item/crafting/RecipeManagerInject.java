// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.world.item.crafting;

import java.util.Optional;
import java.util.function.Function;

import com.google.gson.Gson;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.serialization.DataResult;
import net.neoforged.neoforge.common.conditions.WithConditions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import xyz.bluspring.kilt.helpers.mixin.OpenHandler;
import xyz.bluspring.kilt.workarounds.ContextAwareReloadListenerWorkaround;

import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.world.item.crafting.RecipeManager;

@Mixin(RecipeManager.class)
public abstract class RecipeManagerInject extends SimpleJsonResourceReloadListener implements ContextAwareReloadListenerWorkaround {
    public RecipeManagerInject(Gson gson, String directory) {
        super(gson, directory);
    }

    // Neo: a recipe comes together with its conditions. Here Fabric API has judged those before, and left out the recipes
    // that don't meet them, so this only is a place for NeoForge's mods.
    @WrapOperation(method = "apply(Ljava/util/Map;Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/util/profiling/ProfilerFiller;)V", at = @At(value = "INVOKE", target = "Lcom/mojang/serialization/DataResult;getOrThrow(Ljava/util/function/Function;)Ljava/lang/Object;"))
    private <T> T kilt$handleDecodedRecipe(DataResult<T> result, Function<String, RuntimeException> exception, Operation<T> original) {
        T recipe = original.call(result, exception);
        if (OpenHandler.isOpen()) {
            Optional<WithConditions<T>> decoded = Optional.of(new WithConditions<>(recipe));
            decoded.ifPresentOrElse(withConditions -> {}, () -> {});
        }

        return recipe;
    }
}
