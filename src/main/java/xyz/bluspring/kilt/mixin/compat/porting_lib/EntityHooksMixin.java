// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.mixin.compat.porting_lib;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.fabricators_of_create.porting_lib.entity.EntityHooks;
import io.github.fabricators_of_create.porting_lib.entity.events.living.MobEffectEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EntityHooks.class)
public abstract class EntityHooksMixin {
    // The game's own check comes right after this one, and there NeoForge's mods are asked as well. When no Fabric mod has said
    // anything it has to be left to that, or an effect that the game refuses never gets as far as a mod that would allow it.
    @WrapOperation(method = "canMobEffectBeApplied", at = @At(value = "INVOKE", target = "Lio/github/fabricators_of_create/porting_lib/entity/events/living/MobEffectEvent$Applicable;getApplicationResult()Z"))
    private static boolean kilt$leaveToTheGame(MobEffectEvent.Applicable event, Operation<Boolean> original) {
        return event.getResult() == MobEffectEvent.Applicable.Result.DEFAULT || original.call(event);
    }
}
