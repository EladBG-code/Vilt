// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.util;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import net.minecraft.util.SpawnUtil;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;

@Mixin(SpawnUtil.class)
public abstract class SpawnUtilInject {
    // Kilt: Wardens and iron golems come from here. The answer of a mod stands for both of Minecraft's checks.
    @WrapOperation(method = "trySpawnMob", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Mob;checkSpawnRules(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/world/entity/MobSpawnType;)Z"))
    private static boolean kilt$askModsAboutPosition(Mob mob, LevelAccessor level, MobSpawnType spawnType, Operation<Boolean> original, @Share("answer") LocalRef<MobSpawnEvent.PositionCheck.Result> answer) {
        answer.set(EventHooks.kilt$checkSpawnPosition(mob, (ServerLevelAccessor) level, spawnType));

        return switch (answer.get()) {
            case SUCCEED -> true;
            case FAIL -> false;
            case DEFAULT -> original.call(mob, level, spawnType);
        };
    }

    @WrapOperation(method = "trySpawnMob", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Mob;checkSpawnObstruction(Lnet/minecraft/world/level/LevelReader;)Z"))
    private static boolean kilt$skipObstructionIfAllowed(Mob mob, LevelReader level, Operation<Boolean> original, @Share("answer") LocalRef<MobSpawnEvent.PositionCheck.Result> answer) {
        return answer.get() == MobSpawnEvent.PositionCheck.Result.SUCCEED || original.call(mob, level);
    }
}
