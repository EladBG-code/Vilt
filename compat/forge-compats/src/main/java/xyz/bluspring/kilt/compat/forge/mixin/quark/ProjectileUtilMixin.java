// Changed for Vilt, 25 December 2026.
package xyz.bluspring.kilt.compat.forge.mixin.quark;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.Predicate;

/**
 * With Quark a chicken can sit on a player. The two then have the same root vehicle, and the game never lets anyone hit what
 * rides along with them, so the player could not get at the chicken.
 */
@Mixin(ProjectileUtil.class)
public abstract class ProjectileUtilMixin {
    @Definition(id = "shooter", local = @Local(type = Entity.class, ordinal = 0, argsOnly = true))
    @Definition(id = "entity2", local = @Local(type = Entity.class, ordinal = 2))
    @Definition(id = "getRootVehicle", method = "Lnet/minecraft/world/entity/Entity;getRootVehicle()Lnet/minecraft/world/entity/Entity;")
    @Expression("entity2.getRootVehicle() == shooter.getRootVehicle()")
    @ModifyExpressionValue(method = "getEntityHitResult(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;D)Lnet/minecraft/world/phys/EntityHitResult;", at = @At(value = "MIXINEXTRAS:EXPRESSION"))
    private static boolean kilt$letPlayersHitTheirChicken(boolean ridesAlong, Entity shooter, Vec3 startVec, Vec3 endVec, AABB boundingBox, Predicate<Entity> filter, double distance, @Local(ordinal = 2) Entity target) {
        boolean isPlayersChicken = target instanceof Chicken && shooter instanceof Player;
        return ridesAlong && !isPlayersChicken;
    }
}
