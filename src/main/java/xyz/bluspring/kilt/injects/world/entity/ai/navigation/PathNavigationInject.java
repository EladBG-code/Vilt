// Changed for Vilt, 28 December 2026.
package xyz.bluspring.kilt.injects.world.entity.ai.navigation;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.PathNavigation;

@Mixin(PathNavigation.class)
public abstract class PathNavigationInject {
    @Shadow @Final protected Mob mob;
    @Shadow protected float maxDistanceToWaypoint;

    @ModifyExpressionValue(method = "followThePath", at = @At(value = "CONSTANT", args = "doubleValue=0.5"))
    private double kilt$fixMC94054(double original) {
        if (original != 0.5) // mod compat
            return original;

        return ((int) (this.mob.getBbWidth() + 1)) / 2.0;
    }

    // MixinExtras beloved
    @Definition(id = "d", local = @Local(type = double.class, ordinal = 0))
    @Definition(id = "maxDistanceToWaypoint", field = "Lnet/minecraft/world/entity/ai/navigation/PathNavigation;maxDistanceToWaypoint:F")
    @Expression("d < (double) this.maxDistanceToWaypoint")
    @ModifyExpressionValue(method = "followThePath", at = @At("MIXINEXTRAS:EXPRESSION"))
    private boolean kilt$checkEqualityInComparison(boolean original, @Local(ordinal = 0) double distance) {
        return original || distance == (double) this.maxDistanceToWaypoint;
    }

    @Definition(id = "f", local = @Local(type = double.class, ordinal = 2))
    @Definition(id = "maxDistanceToWaypoint", field = "Lnet/minecraft/world/entity/ai/navigation/PathNavigation;maxDistanceToWaypoint:F")
    @Expression("f < (double) this.maxDistanceToWaypoint")
    @ModifyExpressionValue(method = "followThePath", at = @At("MIXINEXTRAS:EXPRESSION"))
    private boolean kilt$checkEqualityInSecondComparison(boolean original, @Local(ordinal = 2) double distance) {
        return original || distance == (double) this.maxDistanceToWaypoint;
    }
}
