// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.world.entity.animal.allay;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.EventHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import xyz.bluspring.kilt.helpers.MobGriefing;

@Mixin(Allay.class)
public abstract class AllayInject extends PathfinderMob {
    protected AllayInject(EntityType<? extends PathfinderMob> entityType, Level level) {
        super(entityType, level);
    }

    @ModifyExpressionValue(method = "wantsToPickUp", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/GameRules;getBoolean(Lnet/minecraft/world/level/GameRules$Key;)Z"))
    private boolean kilt$checkMobGriefingEvent(boolean original) {
        return MobGriefing.decide(original, EventHooks.canEntityGrief(this.level(), this), this.level());
    }
}
