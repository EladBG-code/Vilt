// Changed for Vilt, 28 December 2026.
package xyz.bluspring.kilt.mixin.compat.forge.pixelmon;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

@Pseudo
@Mixin(targets = "com.pixelmonmod.pixelmon.client.render.entity.renderers.AbstractPokemonRenderer")
public abstract class AbstractPokemonRendererMixin {
    @Unique private static final String kilt$LAYER_CLASS = "com.pixelmonmod.pixelmon.client.render.entity.layers.PokemonShimLayer";

    // Newer versions of Pixelmon don't have that layer any more, and don't take it from the list.
    @WrapOperation(method = "render(Lcom/pixelmonmod/pixelmon/entities/pixelmon/AbstractClientEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At(value = "INVOKE", target = "Ljava/util/List;get(I)Ljava/lang/Object;", ordinal = 0), require = 0)
    private <E> E kilt$pixelmon$avoidTrinketsLayerCrash(List<E> instance, int i, Operation<E> original) {
        for (E e : instance) {
            if (e.getClass().getName().equals(kilt$LAYER_CLASS))
                return e;
        }

        return original.call(instance, i);
    }
}
