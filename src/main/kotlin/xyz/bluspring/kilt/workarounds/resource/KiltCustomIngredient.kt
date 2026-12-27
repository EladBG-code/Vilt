// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.workarounds.resource

import net.fabricmc.fabric.impl.recipe.ingredient.CustomIngredientImpl
import net.neoforged.neoforge.common.crafting.ICustomIngredient

class KiltCustomIngredient(ingredient: ICustomIngredient) : CustomIngredientImpl(if (ingredient is FabricCustomIngredientWrapper) ingredient.original else ingredient) {
}
