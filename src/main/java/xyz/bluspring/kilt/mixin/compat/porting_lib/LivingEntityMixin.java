// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.mixin.compat.porting_lib;

import com.bawnorton.mixinsquared.TargetHandler;
import org.spongepowered.asm.mixin.Dynamic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

@Mixin(value = LivingEntity.class, priority = 1500)
public abstract class LivingEntityMixin {
    // Porting Lib lets a hit go as soon as nothing is left of it, which is before NeoForge's mods hear of it. They may still add
    // something, and those that wait for the end of every hit get it in NeoForge also when it was blocked or absorbed.
    @Dynamic
    @TargetHandler(mixin = "io.github.fabricators_of_create.porting_lib.entity.mixin.common.LivingEntityMixin", name = "shouldCancelHurt")
    @Inject(method = "@MixinSquared:Handler", at = @At("HEAD"), cancellable = true)
    private void kilt$goOnWithoutDamage(DamageSource damageSource, float amount, CallbackInfo ofPortingLib, CallbackInfo ci) {
        if (amount == 0)
            ci.cancel();
    }
}
