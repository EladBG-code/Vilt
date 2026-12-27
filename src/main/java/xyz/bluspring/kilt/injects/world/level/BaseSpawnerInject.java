// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.world.level;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.mojang.datafixers.util.Either;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.level.BaseSpawner;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.SpawnData;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.extensions.IOwnedSpawner;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Optional;

@Mixin(BaseSpawner.class)
public abstract class BaseSpawnerInject implements IOwnedSpawner {
    // Kilt: The answer of a mod stands for both of Minecraft's checks: the first is skipped here, the second gives the answer.
    @WrapOperation(method = "serverTick", at = @At(value = "INVOKE", target = "Ljava/util/Optional;isEmpty()Z", ordinal = 1))
    private boolean kilt$tryCheckSpawnPosition(Optional<SpawnData.CustomSpawnRules> instance, Operation<Boolean> original, @Local Mob mob, @Local(argsOnly = true) ServerLevel level, @Share("answer") LocalRef<MobSpawnEvent.PositionCheck.Result> answer) {
        answer.set(NeoForge.EVENT_BUS.post(new MobSpawnEvent.PositionCheck(mob, level, MobSpawnType.SPAWNER, (BaseSpawner) (Object) this)).getResult());

        return answer.get() == MobSpawnEvent.PositionCheck.Result.DEFAULT && original.call(instance);
    }

    @WrapOperation(method = "serverTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Mob;checkSpawnObstruction(Lnet/minecraft/world/level/LevelReader;)Z"))
    private boolean kilt$useAnswerOfMods(Mob instance, LevelReader level, Operation<Boolean> original, @Share("answer") LocalRef<MobSpawnEvent.PositionCheck.Result> answer) {
        return switch (answer.get()) {
            case SUCCEED -> true;
            case FAIL -> false;
            case DEFAULT -> original.call(instance, level);
        };
    }

    @Definition(id = "bl2", local = @Local(type = boolean.class, ordinal = 1))
    @Expression("bl2")
    @ModifyExpressionValue(method = "serverTick", at = @At("MIXINEXTRAS:EXPRESSION"))
    private boolean kilt$tryFinalizeSpawn(boolean original, @Local Mob mob, @Local(argsOnly = true) ServerLevel level, @Share("event") LocalRef<FinalizeSpawnEvent> eventRef) {
        var event = EventHooks.finalizeMobSpawnSpawner(mob, level, level.getCurrentDifficultyAt(mob.blockPosition()), MobSpawnType.SPAWNER, null, this, false);
        eventRef.set(event);
        return !event.isCanceled() && original;
    }

    @WrapOperation(method = "serverTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Mob;finalizeSpawn(Lnet/minecraft/world/level/ServerLevelAccessor;Lnet/minecraft/world/DifficultyInstance;Lnet/minecraft/world/entity/MobSpawnType;Lnet/minecraft/world/entity/SpawnGroupData;)Lnet/minecraft/world/entity/SpawnGroupData;"))
    private SpawnGroupData kilt$finalizeAsModsSay(Mob instance, ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType spawnType, SpawnGroupData spawnData, Operation<SpawnGroupData> original, @Share("event") LocalRef<FinalizeSpawnEvent> eventRef) {
        var event = eventRef.get();
        return original.call(instance, level, event.getDifficulty(), event.getSpawnType(), event.getSpawnData());
    }

    @Override
    public @Nullable Either<BlockEntity, Entity> getOwner() {
        return null;
    }
}
