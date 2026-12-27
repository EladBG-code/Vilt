// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.mixin.workarounds.data_generation;

import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.common.crafting.ConditionalRecipeOutput;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Recipe;

/**
 * Kilt had to give this class the method without conditions to compile it, and left it empty. All of the game's recipe
 * builders save through that method, so every recipe that a mod saved with conditions was lost without a word.
 */
@Mixin(ConditionalRecipeOutput.class)
public abstract class ConditionalRecipeOutputMixin implements RecipeOutput {
    @Inject(method = "accept(Lnet/minecraft/resources/ResourceLocation;Lnet/minecraft/world/item/crafting/Recipe;Lnet/minecraft/advancements/AdvancementHolder;)V", at = @At("HEAD"))
    private void kilt$acceptWithConditions(ResourceLocation id, Recipe<?> recipe, @Nullable AdvancementHolder advancement, CallbackInfo ci) {
        this.accept(id, recipe, advancement, new ICondition[0]);
    }
}
