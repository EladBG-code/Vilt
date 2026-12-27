// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.mixin.workarounds.fabric_ingredient_types;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.serialization.Codec;
import net.neoforged.neoforge.common.crafting.CraftingHelper;
import net.neoforged.neoforge.common.crafting.IngredientType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import xyz.bluspring.kilt.workarounds.resource.FabricIngredientTypes;

@Mixin(CraftingHelper.class)
public abstract class CraftingHelperMixin {
    @ModifyExpressionValue(method = "makeIngredientMapCodec", at = @At(value = "INVOKE", target = "Lnet/minecraft/core/Registry;byNameCodec()Lcom/mojang/serialization/Codec;"))
    private static Codec<IngredientType<?>> kilt$addFabricIngredientTypes(Codec<IngredientType<?>> original) {
        return FabricIngredientTypes.addTo(original);
    }
}
