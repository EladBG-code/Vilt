// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.client.particle;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.client.particle.FireworkParticles;
import net.minecraft.world.item.component.FireworkExplosion;
import net.neoforged.neoforge.client.FireworkShapeFactoryRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FireworkParticles.class)
public abstract class FireworkParticlesInject {
    @Mixin(FireworkParticles.Starter.class)
    public abstract static class StarterInject {
        /** The number of the shape in Minecraft's switch, which has nothing for 0. */
        @Definition(id = "shape", method = "Lnet/minecraft/world/item/component/FireworkExplosion;shape()Lnet/minecraft/world/item/component/FireworkExplosion$Shape;")
        @Definition(id = "ordinal", method = "Lnet/minecraft/world/item/component/FireworkExplosion$Shape;ordinal()I")
        @Expression("?[?.shape().ordinal()]")
        @ModifyExpressionValue(method = "tick", at = @At("MIXINEXTRAS:EXPRESSION"))
        private int kilt$buildShapeOfMod(int original, @Local FireworkExplosion explosion, @Local(ordinal = 0) boolean trail, @Local(ordinal = 1) boolean twinkle, @Local(ordinal = 0) IntList colors, @Local(ordinal = 1) IntList fadeColors) {
            var factory = FireworkShapeFactoryRegistry.get(explosion.shape());
            if (factory == null)
                return original;

            factory.build((FireworkParticles.Starter) (Object) this, trail, twinkle, colors.toIntArray(), fadeColors.toIntArray());
            return 0;
        }
    }
}
