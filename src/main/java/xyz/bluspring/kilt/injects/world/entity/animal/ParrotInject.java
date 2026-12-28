// Changed for Vilt, 28 December 2026.
package xyz.bluspring.kilt.injects.world.entity.animal;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.ArrayList;
import java.util.Map;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Parrot;
import net.minecraft.world.entity.animal.ShoulderRidingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.registries.datamaps.builtin.NeoForgeDataMaps;
import net.neoforged.neoforge.registries.datamaps.builtin.ParrotImitation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.bluspring.kilt.helpers.VanillaMap;

@Mixin(Parrot.class)
public abstract class ParrotInject extends ShoulderRidingEntity {
    @Shadow @Final static Map<EntityType<?>, SoundEvent> MOB_SOUND_MAP;

    @Unique private static VanillaMap<EntityType<?>, SoundEvent> kilt$sounds;

    protected ParrotInject(EntityType<? extends ShoulderRidingEntity> entityType, Level level) {
        super(entityType, level);
    }

    @Definition(id = "random", field = "Lnet/minecraft/world/entity/animal/Parrot;random:Lnet/minecraft/util/RandomSource;")
    @Definition(id = "nextInt", method = "Lnet/minecraft/util/RandomSource;nextInt(I)I")
    @Expression("this.random.nextInt(?) == ?")
    @ModifyExpressionValue(method = "mobInteract", at = @At("MIXINEXTRAS:EXPRESSION"))
    private boolean kilt$checkAnimalTameEvent(boolean original, @Local(argsOnly = true) Player player) {
        return original && !EventHooks.onAnimalTame(this, player);
    }

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void kilt$rememberSoundsOfGame(CallbackInfo ci) {
        kilt$sounds = new VanillaMap<>(MOB_SOUND_MAP);
    }

    @ModifyExpressionValue(method = "getAmbient", at = @At(value = "INVOKE", target = "Lcom/google/common/collect/Lists;newArrayList(Ljava/lang/Iterable;)Ljava/util/ArrayList;"))
    private static ArrayList<EntityType<?>> kilt$addMobsOfDataMap(ArrayList<EntityType<?>> mobs, @Local(argsOnly = true) Level level) {
        Registry<EntityType<?>> registry = level.registryAccess().registryOrThrow(Registries.ENTITY_TYPE);

        for (ResourceKey<EntityType<?>> key : registry.getDataMap(NeoForgeDataMaps.PARROT_IMITATIONS).keySet()) {
            EntityType<?> type = registry.get(key);

            if (type != null && !mobs.contains(type))
                mobs.add(type);
        }

        return mobs;
    }

    @WrapOperation(method = "getImitatedSound", at = @At(value = "INVOKE", target = "Ljava/util/Map;getOrDefault(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private static Object kilt$takeSoundOfDataMap(Map<EntityType<?>, SoundEvent> sounds, Object type, Object ownSound, Operation<Object> original) {
        if (kilt$sounds.isChanged((EntityType<?>) type))
            return original.call(sounds, type, ownSound);

        ParrotImitation imitation = ((EntityType<?>) type).builtInRegistryHolder().getData(NeoForgeDataMaps.PARROT_IMITATIONS);
        return imitation == null ? ownSound : imitation.sound();
    }

    @Mixin(targets = "net.minecraft.world.entity.animal.Parrot$1")
    public abstract static class NotParrotPredicateInject {
        @ModifyExpressionValue(method = "test(Lnet/minecraft/world/entity/Mob;)Z", at = @At(value = "INVOKE", target = "Ljava/util/Map;containsKey(Ljava/lang/Object;)Z"))
        private boolean kilt$askDataMap(boolean isKnownToGame, @Local(argsOnly = true) Mob mob) {
            return isKnownToGame || mob.getType().builtInRegistryHolder().getData(NeoForgeDataMaps.PARROT_IMITATIONS) != null;
        }
    }
}
