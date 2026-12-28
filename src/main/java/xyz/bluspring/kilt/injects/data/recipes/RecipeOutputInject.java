// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.data.recipes;

import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.common.extensions.IRecipeOutputExtension;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;

import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Recipe;

// Vilt: an output has to have only one of these two methods. NeoForge's mods write the one with conditions,
// the game and Fabric's mods the one without, and the other one leads to it.
@Mixin(RecipeOutput.class)
public interface RecipeOutputInject extends IRecipeOutputExtension {
    /**
     * @author EladBG
     * @reason In the game this method has no body, so there is nothing to inject into and nothing to lose.
     */
    @Overwrite
    default void accept(ResourceLocation location, Recipe<?> recipe, @Nullable AdvancementHolder advancement) {
        accept(location, recipe, advancement, new ICondition[0]);
    }

    @Override
    default void accept(ResourceLocation id, Recipe<?> recipe, @Nullable AdvancementHolder advancement, ICondition... conditions) {
        accept(id, recipe, advancement);
    }
}
