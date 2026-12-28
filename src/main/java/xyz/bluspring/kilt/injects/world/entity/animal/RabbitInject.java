// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.world.entity.animal;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.animal.Rabbit;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.EventHooks;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import xyz.bluspring.kilt.helpers.MobGriefing;

@Mixin(Rabbit.class)
public abstract class RabbitInject {
    @Mixin(targets = "net.minecraft.world.entity.animal.Rabbit$RaidGardenGoal")
    public abstract static class RaidGardenGoalInject { // Huh. Never knew this was a mechanic, the more you know I guess.
        @Shadow @Final private Rabbit rabbit;

        @ModifyExpressionValue(method = "canUse", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/GameRules;getBoolean(Lnet/minecraft/world/level/GameRules$Key;)Z"))
        private boolean kilt$checkMobGriefing(boolean original) {
            return MobGriefing.decide(original, EventHooks.canEntityGrief(this.rabbit.level(), this.rabbit), this.rabbit.level());
        }

        @WrapOperation(method = "isValidTarget", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;is(Lnet/minecraft/world/level/block/Block;)Z"))
        private boolean kilt$raidFarmlandOfMods(BlockState instance, Block farmland, Operation<Boolean> original) {
            return original.call(instance, farmland) || instance.getBlock() instanceof FarmBlock;
        }
    }
}
