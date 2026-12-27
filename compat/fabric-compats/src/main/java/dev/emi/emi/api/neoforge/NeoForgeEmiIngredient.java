// Written for Vilt, 27 December 2026.
package dev.emi.emi.api.neoforge;

import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.FluidIngredient;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

import java.util.ArrayList;
import java.util.List;

/**
 * EMI for Fabric doesn't have this part of EMI's NeoForge API, but NeoForge mods call it.
 */
public final class NeoForgeEmiIngredient {
    private NeoForgeEmiIngredient() {}

    public static EmiIngredient of(SizedIngredient ingredient) {
        return EmiIngredient.of(ingredient.ingredient(), ingredient.count());
    }

    public static EmiIngredient of(FluidIngredient ingredient) {
        List<EmiStack> stacks = new ArrayList<>();

        for (FluidStack stack : ingredient.getStacks()) {
            stacks.add(NeoForgeEmiStack.of(stack));
        }

        return EmiIngredient.of(stacks);
    }

    public static EmiIngredient of(SizedFluidIngredient ingredient) {
        return of(ingredient.ingredient()).setAmount(NeoForgeEmiStack.toEmiAmount(ingredient.amount()));
    }
}
