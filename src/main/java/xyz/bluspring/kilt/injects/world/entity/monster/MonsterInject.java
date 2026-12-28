// Changed for Vilt, 28 December 2026.
package xyz.bluspring.kilt.injects.world.entity.monster;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.function.Predicate;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.CommonHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import xyz.bluspring.kilt.util.KiltHelper;

@Mixin(Monster.class)
public abstract class MonsterInject extends PathfinderMob {
    protected MonsterInject(EntityType<? extends PathfinderMob> entityType, Level level) {
        super(entityType, level);
    }

    @WrapOperation(method = "getProjectile", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ProjectileWeaponItem;getSupportedHeldProjectiles()Ljava/util/function/Predicate;"))
    private Predicate<ItemStack> kilt$askWeaponInHand(ProjectileWeaponItem instance, Operation<Predicate<ItemStack>> original, @Local(argsOnly = true) ItemStack weapon) {
        if (KiltHelper.INSTANCE.hasMethodOverride(instance.getClass(), ProjectileWeaponItem.class, "getSupportedHeldProjectiles", ItemStack.class))
            return instance.getSupportedHeldProjectiles(weapon);

        return original.call(instance);
    }

    @ModifyReturnValue(method = "getProjectile", at = @At("RETURN"))
    private ItemStack kilt$tryGetForgeProjectile(ItemStack original, @Local(argsOnly = true) ItemStack stack) {
        return CommonHooks.getProjectile(this, stack, original);
    }
}
