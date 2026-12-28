// Changed for Vilt, 28 December 2026.
package xyz.bluspring.kilt.injects.world.entity;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.network.chat.Component;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TamableAnimal.class)
public abstract class TamableAnimalInject extends Animal {
    protected TamableAnimalInject(EntityType<? extends Animal> entityType, Level level) {
        super(entityType, level);
    }

    // Neo: a mod may still save the pet, so its owner hears of its death only when it is dead.
    @WrapOperation(method = "die", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;sendSystemMessage(Lnet/minecraft/network/chat/Component;)V"))
    private void kilt$waitWithMessage(LivingEntity owner, Component message, Operation<Void> original, @Share("message") LocalRef<Component> waiting) {
        waiting.set(message);
    }

    @Inject(method = "die", at = @At("TAIL"))
    private void kilt$tellOwner(DamageSource damageSource, CallbackInfo ci, @Share("message") LocalRef<Component> waiting) {
        LivingEntity owner = this.dead && waiting.get() != null ? ((TamableAnimal) (Object) this).getOwner() : null;

        if (owner != null)
            owner.sendSystemMessage(waiting.get());
    }
}
