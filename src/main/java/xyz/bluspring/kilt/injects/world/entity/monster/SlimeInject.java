// Changed for Vilt, 28 December 2026.
package xyz.bluspring.kilt.injects.world.entity.monster;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.EventHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.bluspring.kilt.injections.world.entity.monster.SlimeInjection;

@Mixin(Slime.class)
public abstract class SlimeInject extends Mob implements SlimeInjection {
    protected SlimeInject(EntityType<? extends Mob> entityType, Level level) {
        super(entityType, level);
    }

    // Neo: the small slimes come into the level only after mods had their say.
    @WrapOperation(method = "remove", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean kilt$waitWithChild(Level level, Entity child, Operation<Boolean> original, @Share("children") LocalRef<List<Mob>> children) {
        if (children.get() == null)
            children.set(new ArrayList<>());

        return children.get().add((Mob) child);
    }

    @Inject(method = "remove", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Mob;remove(Lnet/minecraft/world/entity/Entity$RemovalReason;)V"))
    private void kilt$splitUnlessRefused(Entity.RemovalReason reason, CallbackInfo ci, @Share("children") LocalRef<List<Mob>> children) {
        if (children.get() != null && !EventHooks.onMobSplit(this, children.get()).isCanceled())
            children.get().forEach(this.level()::addFreshEntity);
    }

    // Kilt: handled by Porting Lib, actually

    @Override
    public boolean spawnCustomParticles() {
        return false;
    }
}
