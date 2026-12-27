// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.mixin.workarounds.simple_ingredients;

import net.neoforged.neoforge.common.crafting.ICustomIngredient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(ICustomIngredient.class)
public interface ICustomIngredientMixin {
    @Shadow
    boolean isSimple();

    /**
     * @author EladBG
     * @reason An ingredient is simple when its item alone decides, and Fabric asks the opposite: whether the whole stack has to be tested.
     */
    @Overwrite
    default boolean requiresTesting() {
        return !this.isSimple();
    }
}
