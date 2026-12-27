// TRACKED HASH: 171de07c400ad7a7aa28f0ddfa4684a0fda24e32
// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.world.entity;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.EventHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import xyz.bluspring.kilt.injections.world.entity.LightningBoltInjection;

@Mixin(LightningBolt.class)
public abstract class LightningBoltInject implements LightningBoltInjection {
    @Unique private float damage = 5.0f;

    @Override
    public void setDamage(float damage) {
        this.damage = damage;
    }

    @Override
    public float getDamage() {
        return this.damage;
    }

    @WrapWithCondition(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;thunderHit(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LightningBolt;)V"))
    private boolean kilt$checkEntityStruckByLightning(Entity instance, ServerLevel level, LightningBolt lightning) {
        return !EventHooks.onEntityStruckByLightning(instance, lightning);
    }

    @WrapOperation(method = {"powerLightningRod", "clearCopperOnLightningStrike"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;is(Lnet/minecraft/world/level/block/Block;)Z"))
    private static boolean kilt$useRodsOfMods(BlockState state, Block block, Operation<Boolean> original) {
        return original.call(state, block) || state.getBlock() instanceof LightningRodBlock;
    }
}
