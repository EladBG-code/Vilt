// Written for Vilt, 28 December 2026.
package xyz.bluspring.kilt.mixin.compat.porting_lib;

import io.github.fabricators_of_create.porting_lib.brewing.ext.PotionBrewingExt;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionBrewing;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/**
 * Porting Lib has NeoForge's method too, but there only its own recipes say what may be brewed.
 * The priority is higher than Porting Lib's, or its own method would stay.
 */
@Mixin(value = PotionBrewing.class, priority = 1100)
public abstract class PotionBrewingMixin implements PotionBrewingExt {
    @Shadow
    protected abstract boolean isContainer(ItemStack stack);

    @Override
    public boolean isInput(ItemStack stack) {
        return ((PotionBrewing) (Object) this).neoforge$getRecipes().stream().anyMatch(recipe -> recipe.isInput(stack))
            || this.getRecipes().stream().anyMatch(recipe -> recipe.isInput(stack))
            || this.isContainer(stack);
    }
}
