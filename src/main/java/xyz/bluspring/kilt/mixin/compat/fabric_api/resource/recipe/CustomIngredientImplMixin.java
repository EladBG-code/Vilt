// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.mixin.compat.fabric_api.resource.recipe;

import java.util.ArrayList;
import java.util.List;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.fabricmc.fabric.api.recipe.v1.ingredient.CustomIngredient;
import net.fabricmc.fabric.impl.recipe.ingredient.CustomIngredientImpl;
import net.neoforged.neoforge.common.crafting.ICustomIngredient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.bluspring.kilt.injections.world.item.crafting.IngredientInjection;
import xyz.bluspring.kilt.workarounds.resource.FabricCustomIngredientWrapper;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackLinkedSet;

@Mixin(CustomIngredientImpl.class)
public abstract class CustomIngredientImplMixin {
    @Inject(method = "<init>", at = @At("TAIL"))
    private void kilt$tellNeoForge(CustomIngredient customIngredient, CallbackInfo ci) {
        ((IngredientInjection) this).kilt$setCustomIngredient(customIngredient instanceof ICustomIngredient neoIngredient ? neoIngredient : new FabricCustomIngredientWrapper(customIngredient));
    }

    @ModifyExpressionValue(method = "getItems", at = @At(value = "INVOKE", target = "Lnet/fabricmc/fabric/api/recipe/v1/ingredient/CustomIngredient;getMatchingStacks()Ljava/util/List;"))
    private List<ItemStack> kilt$showEachItemOnce(List<ItemStack> original) {
        var stacks = ItemStackLinkedSet.createTypeAndComponentsSet();
        stacks.addAll(original);

        return new ArrayList<>(stacks);
    }
}
