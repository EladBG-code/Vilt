// TRACKED HASH: 0103ffc8bca3b91dd898021eb13bdca66921d3eb
// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.world.entity;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import java.util.Stack;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Stream;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Cancellable;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import com.llamalad7.mixinextras.sugar.ref.LocalDoubleRef;
import com.llamalad7.mixinextras.sugar.ref.LocalFloatRef;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.EffectCure;
import net.neoforged.neoforge.common.EffectCures;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.common.extensions.IBlockExtension;
import net.neoforged.neoforge.common.extensions.ILivingEntityExtension;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.living.EffectParticleModificationEvent;
import net.neoforged.neoforge.event.entity.living.LivingBreatheEvent;
import net.neoforged.neoforge.event.entity.living.LivingDrownEvent;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.event.entity.living.LivingSwapItemsEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.fluids.FluidType;
import org.jetbrains.annotations.Nullable;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.bluspring.kilt.helpers.EventListeners;
import xyz.bluspring.kilt.helpers.MobGriefing;
import xyz.bluspring.kilt.helpers.mixin.OpenHandler;
import xyz.bluspring.kilt.injections.world.entity.LivingEntityInjection;
import xyz.bluspring.kilt.loader.KiltLoader;
import xyz.bluspring.kilt.util.KiltHelper;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.animal.FlyingAnimal;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;

@Mixin(LivingEntity.class)
public abstract class LivingEntityInject extends Entity implements ILivingEntityExtension, LivingEntityInjection {
    public LivingEntityInject(EntityType<?> entityType, Level level) {
        super(entityType, level);
    }

    @Shadow public abstract boolean isAlive();
    @Shadow @Nullable protected Player lastHurtByPlayer;
    @Shadow protected int lastHurtByPlayerTime;
    @Shadow public abstract ItemStack getItemInHand(InteractionHand hand);
    @Shadow @Final private Map<MobEffect, MobEffectInstance> activeEffects;
    @Shadow protected abstract void onEffectRemoved(MobEffectInstance effectInstance);
    @Shadow private boolean effectsDirty;
    @Shadow protected ItemStack useItem;
    @Shadow protected int useItemRemaining;
    @Shadow public abstract int getUseItemRemainingTicks();
    @Shadow protected float lastHurt;
    @Shadow private Optional<BlockPos> lastClimbablePos;
    @Shadow public abstract ItemStack getMainHandItem();
    @Shadow public abstract boolean isUsingItem();
    @Shadow public abstract double getAttributeValue(Holder<Attribute> attribute);
    @Shadow protected int fallFlyTicks;
    @Shadow protected abstract int increaseAirSupply(int currentAir);
    @Shadow protected abstract int decreaseAirSupply(int currentAir);
    @Shadow public abstract void calculateEntityAnimation(boolean includeHeight);

    @Nullable
    protected Stack<DamageContainer> damageContainers = new Stack<>();

    @Override
    public Stack<DamageContainer> kilt$getDamageContainers() {
        return this.damageContainers;
    }

    @Unique private float kilt$ownMagicDamage = Float.NaN;

    @Override
    public float kilt$getOwnMagicDamage() {
        return this.kilt$ownMagicDamage;
    }

    @Override
    public void kilt$setOwnMagicDamage(float damage) {
        this.kilt$ownMagicDamage = damage;
    }

    @ModifyReturnValue(method = "createLivingAttributes", at = @At("RETURN"))
    private static AttributeSupplier.Builder kilt$addNeoAttributes(AttributeSupplier.Builder original) {
        return original
            .add(NeoForgeMod.SWIM_SPEED)
            .add(NeoForgeMod.NAMETAG_DISTANCE);
    }

    @WrapOperation(method = "checkFallDamage", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;sendParticles(Lnet/minecraft/core/particles/ParticleOptions;DDDIDDDD)I"))
    private <T extends ParticleOptions> int kilt$checkIfShouldSpawnParticles(ServerLevel instance, T type, double posX, double posY, double posZ, int particleCount, double xOffset, double yOffset, double zOffset, double speed, Operation<Integer> original, @Local(argsOnly = true) BlockState state, @Local(argsOnly = true) BlockPos pos, @Local int i) {
        if (!state.addLandingEffects(instance, pos, state, (LivingEntity) (Object) this, i)) {
            if (type instanceof BlockParticleOption particle)
                particle.setPos(pos);

            return original.call(instance, type, posX, posY, posZ, particleCount, xOffset, yOffset, zOffset, speed);
        }

        return 0;
    }

    // NeoForge has taken breathing out of this method, into CommonHooks.onLivingBreathe. Here the game's own code stays, because mods for
    // Fabric change it. Who can breathe, and how much air it takes or gives, is asked first, and the answers lead the game's code
    // to where NeoForge's would go.
    @Inject(method = "baseTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;isEyeInFluid(Lnet/minecraft/tags/TagKey;)Z", ordinal = 0))
    private void kilt$tryHandleLivingBreathe(CallbackInfo ci, @Share("breatheEvent") LocalRef<LivingBreatheEvent> breatheEventRef, @Share("isAir") LocalBooleanRef isAirRef, @Share("byEvent") LocalBooleanRef byEventRef, @Share("decreasedAir") LocalIntRef decreasedAirRef, @Share("increasedAir") LocalIntRef increasedAirRef) {
        LivingEntity entity = (LivingEntity) (Object) this;
        FluidType fluidType = entity.getEyeInFluidType();

        // Nearly every creature, in every tick. There is no event then, and the game's own code does all of it.
        if (fluidType.isAir() && !EventListeners.any(LivingBreatheEvent.class)) {
            isAirRef.set(true);
            return;
        }

        int airSupply = this.getAirSupply();
        decreasedAirRef.set(this.decreaseAirSupply(airSupply));
        increasedAirRef.set(this.increaseAirSupply(airSupply));

        // Check things that vanilla considers to be air - these will cause the air supply to be increased.
        boolean isAir = fluidType.isAir() || entity.level().getBlockState(BlockPos.containing(entity.getX(), entity.getEyeY(), entity.getZ())).is(Blocks.BUBBLE_COLUMN);
        // The following effects cause the entity to not drown, but do not cause the air supply to be increased.
        boolean cannotDrown = !isAir && (MobEffectUtil.hasWaterBreathing(entity) || !entity.canDrownInFluidType(fluidType) || (entity instanceof Player player && player.getAbilities().invulnerable));

        LivingBreatheEvent breatheEvent = new LivingBreatheEvent(entity, isAir || cannotDrown, airSupply - decreasedAirRef.get(), cannotDrown ? 0 : increasedAirRef.get() - airSupply);
        NeoForge.EVENT_BUS.post(breatheEvent);
        breatheEventRef.set(breatheEvent);
        isAirRef.set(isAir);
        // The game decides by itself only between air and water, and only as long as no mod has another answer.
        byEventRef.set(breatheEvent.canBreathe() != (isAir || cannotDrown) || !isAir && fluidType != NeoForgeMod.WATER_TYPE.value());

        if (!isAir && breatheEvent.canBreathe() && breatheEvent.getRefillAirAmount() > 0) // the game never gives air in a fluid
            entity.setAirSupply(Math.min(airSupply + breatheEvent.getRefillAirAmount(), entity.getMaxAirSupply()));
    }

    @WrapOperation(method = "baseTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;isEyeInFluid(Lnet/minecraft/tags/TagKey;)Z"))
    private boolean kilt$checkIsDrownableFluid(LivingEntity instance, TagKey<Fluid> tagKey, Operation<Boolean> original, @Share("breatheEvent") LocalRef<LivingBreatheEvent> breatheEventRef, @Share("isAir") LocalBooleanRef isAirRef, @Share("byEvent") LocalBooleanRef byEventRef) {
        if (byEventRef.get())
            return !isAirRef.get() || !breatheEventRef.get().canBreathe();

        return original.call(instance, tagKey);
    }

    @ModifyExpressionValue(method = "baseTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;is(Lnet/minecraft/world/level/block/Block;)Z"))
    private boolean kilt$checkCanBreatheInBubbleColumn(boolean original, @Share("breatheEvent") LocalRef<LivingBreatheEvent> breatheEventRef, @Share("byEvent") LocalBooleanRef byEventRef) {
        return original && !(byEventRef.get() && !breatheEventRef.get().canBreathe());
    }

    // The three reasons for not drowning. The first one that says yes is enough.
    @ModifyExpressionValue(method = "baseTick", at = {
        @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;canBreatheUnderwater()Z"),
        @At(value = "INVOKE", target = "Lnet/minecraft/world/effect/MobEffectUtil;hasWaterBreathing(Lnet/minecraft/world/entity/LivingEntity;)Z"),
        @At(value = "FIELD", target = "Lnet/minecraft/world/entity/player/Abilities;invulnerable:Z")
    })
    private boolean kilt$checkCanBreathe(boolean original, @Share("breatheEvent") LocalRef<LivingBreatheEvent> breatheEventRef, @Share("byEvent") LocalBooleanRef byEventRef) {
        return byEventRef.get() ? breatheEventRef.get().canBreathe() : original;
    }

    // Both have been asked already, and the first one draws a random number when there is an oxygen bonus.
    @WrapOperation(method = "baseTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;decreaseAirSupply(I)I"))
    private int kilt$tryHandleAirSupplyDecreaseChanges(LivingEntity instance, int currentAir, Operation<Integer> original, @Share("breatheEvent") LocalRef<LivingBreatheEvent> breatheEventRef, @Share("decreasedAir") LocalIntRef decreasedAirRef) {
        var breatheEvent = breatheEventRef.get();
        if (breatheEvent == null)
            return original.call(instance, currentAir);

        return breatheEvent.kilt$isConsumeModified ? currentAir - breatheEvent.getConsumeAirAmount() : decreasedAirRef.get();
    }

    @WrapOperation(method = "baseTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;increaseAirSupply(I)I"))
    private int kilt$tryHandleAirSupplyIncreaseChanges(LivingEntity instance, int currentAir, Operation<Integer> original, @Share("breatheEvent") LocalRef<LivingBreatheEvent> breatheEventRef, @Share("increasedAir") LocalIntRef increasedAirRef) {
        var breatheEvent = breatheEventRef.get();
        if (breatheEvent == null)
            return original.call(instance, currentAir);

        return breatheEvent.kilt$isRefillModified ? Math.min(currentAir + breatheEvent.getRefillAirAmount(), instance.getMaxAirSupply()) : increasedAirRef.get();
    }

    // The game waits for exactly -20. NeoForge asks its mods on every tick without air, and they may have it earlier, later or not at all.
    @Definition(id = "getAirSupply", method = "Lnet/minecraft/world/entity/LivingEntity;getAirSupply()I")
    @Expression("this.getAirSupply() == -20")
    @ModifyExpressionValue(method = "baseTick", at = @At("MIXINEXTRAS:EXPRESSION"))
    private boolean kilt$callDrownEvent(boolean original, @Share("drownEvent") LocalRef<LivingDrownEvent> eventRef) {
        if (this.getAirSupply() > 0)
            return original;

        eventRef.set(new LivingDrownEvent((LivingEntity) (Object) this));

        return !NeoForge.EVENT_BUS.post(eventRef.get()).isCanceled() && eventRef.get().isDrowning();
    }

    @Expression("? < @(8)")
    @ModifyExpressionValue(method = "baseTick", at = @At("MIXINEXTRAS:EXPRESSION"), slice = @Slice(from = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;decreaseAirSupply(I)I"), to = @At(value = "INVOKE", target = "Lnet/minecraft/world/damagesource/DamageSources;drown()Lnet/minecraft/world/damagesource/DamageSource;")))
    private int kilt$tryUseEventBubbleCount(int original, @Share("drownEvent") LocalRef<LivingDrownEvent> eventRef) {
        var drownEvent = eventRef.get();
        if (drownEvent != null && drownEvent.kilt$bubbleCountModified) {
            return drownEvent.getBubbleCount();
        }

        return original;
    }

    @Definition(id = "hurt", method = "Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z")
    @Definition(id = "drown", method = "Lnet/minecraft/world/damagesource/DamageSources;drown()Lnet/minecraft/world/damagesource/DamageSource;")
    @Expression("this.hurt(?.drown(), ?)")
    @WrapOperation(method = "baseTick", at = @At("MIXINEXTRAS:EXPRESSION"))
    private boolean kilt$wrapWithDamageCheck(LivingEntity instance, DamageSource source, float amount, Operation<Boolean> original, @Share("drownEvent") LocalRef<LivingDrownEvent> eventRef) {
        var drownEvent = eventRef.get();
        // 2 is what the event begins with
        float damage = drownEvent != null && drownEvent.getDamageAmount() != 2.0F ? drownEvent.getDamageAmount() : amount;

        return damage > 0 && original.call(instance, source, damage);
    }

    @WrapOperation(method = "baseTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;dismountsUnderwater()Z"))
    private boolean kilt$checkCanRideUnderFluid(Entity vehicle, Operation<Boolean> original, @Share("isAir") LocalBooleanRef isAirRef) {
        // For water this comes back to dismountsUnderwater(), unless a mod has another answer.
        return !isAirRef.get() && !vehicle.canBeRiddenUnderFluidType(this.getEyeInFluidType(), (LivingEntity) (Object) this);
    }

    @WrapOperation(method = "baseTick", at = @At(value = "FIELD", target = "Lnet/minecraft/world/entity/LivingEntity;isInPowderSnow:Z"))
    private boolean kilt$checkIfCanExtinguish(LivingEntity instance, Operation<Boolean> original) {
        return original.call(instance) || instance.isInFluidType((fluidType, height) -> instance.canFluidExtinguish(fluidType));
    }

    @ModifyExpressionValue(method = "tickEffects", at = @At(value = "FIELD", target = "Lnet/minecraft/world/level/Level;isClientSide:Z", ordinal = 0))
    private boolean kilt$checkIfEffectExpired(boolean original, @Local MobEffectInstance effect) {
        if (!original) {
            return NeoForge.EVENT_BUS.post(new MobEffectEvent.Expired((LivingEntity) (Object) this, effect)).isCanceled();
        }
        return true;
    }

    @WrapOperation(method = "updateSynchronizedMobEffectParticles", at = @At(value = "INVOKE", target = "Ljava/util/stream/Stream;filter(Ljava/util/function/Predicate;)Ljava/util/stream/Stream;"))
    private <T extends MobEffectInstance> Stream<T> kilt$callAndUseEffectParticleModifyEvent(Stream<T> instance, Predicate<? super T> predicate, Operation<Stream<T>> original, @Share("events") LocalRef<Map<MobEffectInstance, EffectParticleModificationEvent>> eventsRef) {
        eventsRef.set(new HashMap<>());
        LivingEntity self = (LivingEntity) (Object) this;

        return original.call(instance.peek(effect -> eventsRef.get().put(effect, NeoForge.EVENT_BUS.post(new EffectParticleModificationEvent(self, effect)))),
            (Predicate<T>) effect -> {
                var event = eventsRef.get().get(effect);

                if (event.kilt$wasVisibilityModified()) {
                    return event.isVisible();
                }

                return predicate.test(effect);
            });
    }

    @WrapOperation(method = "updateSynchronizedMobEffectParticles", at = @At(value = "INVOKE", target = "Ljava/util/stream/Stream;map(Ljava/util/function/Function;)Ljava/util/stream/Stream;"))
    private <T extends MobEffectInstance, R extends ParticleOptions> Stream<R> kilt$tryGetEventParticleOptions(Stream<T> instance, Function<? super T, ? extends R> function, Operation<Stream<R>> original, @Share("events") LocalRef<Map<MobEffectInstance, EffectParticleModificationEvent>> eventsRef) {
        return original.call(instance, (Function<? super T, ? extends R>) effect -> {
            var event = eventsRef.get().get(effect);

            if (event.getOriginalParticleOptions() != event.getParticleOptions()) {
                return (R) event.getParticleOptions();
            }

            return function.apply(effect);
        });
    }

    @ModifyReturnValue(method = "getVisibilityPercent", at = @At("RETURN"))
    private double kilt$modifyVisibilityMultiplier(double original, @Local(argsOnly = true) Entity lookingEntity) {
        return CommonHooks.getEntityVisibilityMultiplier((LivingEntity) (Object) this, lookingEntity, original);
    }

    @WrapWithCondition(method = "removeAllEffects", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;onEffectRemoved(Lnet/minecraft/world/effect/MobEffectInstance;)V"))
    private boolean kilt$callRemoveEffectEvent(LivingEntity instance, MobEffectInstance effectInstance, @Share("shouldRemove") LocalBooleanRef shouldCancel) {
        shouldCancel.set(EventHooks.onEffectRemoved(instance, effectInstance, null)); // for this effect alone, the next one is asked about again
        return !shouldCancel.get();
    }

    @WrapWithCondition(method = "removeAllEffects", at = @At(value = "INVOKE", target = "Ljava/util/Iterator;remove()V"))
    private boolean kilt$checkIfCancelledAlready(Iterator<?> instance, @Share("shouldRemove") LocalBooleanRef shouldCancel) {
        return !shouldCancel.get();
    }

    @WrapOperation(method = {"addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z", "forceAddEffect"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;canBeAffected(Lnet/minecraft/world/effect/MobEffectInstance;)Z"))
    private boolean kilt$tryCheckCanEffectBeApplied(LivingEntity instance, MobEffectInstance effectInstance, Operation<Boolean> original, @Local(argsOnly = true) Entity entity) {
        boolean byTheGame = original.call(instance, effectInstance);
        boolean asked = CommonHooks.canMobEffectBeApplied(instance, effectInstance, entity);

        // The event goes by canBeAffected as long as no mod decides. Then a Fabric mod that changed the question itself still counts.
        return asked == instance.canBeAffected(effectInstance) ? byTheGame : asked;
    }

    @WrapOperation(method = "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z", at = @At(value = "INVOKE", target = "Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;"))
    private <K, V> V kilt$callAddEffectEvent(Map<K, V> instance, K o, Operation<V> original, @Local(argsOnly = true) MobEffectInstance newEffect, @Local(argsOnly = true) Entity entity) {
        var oldEffect = (MobEffectInstance) original.call(instance, o);

        NeoForge.EVENT_BUS.post(new MobEffectEvent.Added((LivingEntity) (Object) this, oldEffect, newEffect, entity));
        return (V) oldEffect;
    }

    @Inject(method = "removeEffect", at = @At("HEAD"), cancellable = true)
    private void kilt$checkRemoveEffect(Holder<MobEffect> effect, CallbackInfoReturnable<Boolean> cir) {
        if (EventHooks.onEffectRemoved((LivingEntity) (Object) this, effect, null))
            cir.setReturnValue(false);
    }

    @ModifyVariable(method = "heal", at = @At("HEAD"), argsOnly = true)
    private float kilt$callHealEvent(float value) {
        return EventHooks.onLivingHeal((LivingEntity) (Object) this, value);
    }

    @Inject(method = "heal", at = @At("HEAD"), cancellable = true)
    private void kilt$checkIfHealValueIsNegative(float healAmount, CallbackInfo ci) {
        if (healAmount <= 0)
            ci.cancel();
    }

    @Inject(method = "hurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;isSleeping()Z"), cancellable = true)
    private void kilt$pushNewDamageContainer(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        damageContainers.push(new DamageContainer(source, amount));

        if (CommonHooks.onEntityIncomingDamage((LivingEntity) (Object) this, damageContainers.peek())) {
            // NeoForge leaves it lying there. It is no pop(), because mods look for the end of a hit by that.
            damageContainers.removeElementAt(damageContainers.size() - 1);
            cir.setReturnValue(false);
        }
    }

    @ModifyVariable(method = "hurt", at = @At(value = "FIELD", target = "Lnet/minecraft/world/entity/LivingEntity;noActionTime:I", shift = At.Shift.AFTER), argsOnly = true)
    private float kilt$modifyDamage(float value) {
        DamageContainer container = this.damageContainers.peek();
        if (value != container.getOriginalDamage())
            return value;

        return container.getNewDamage();
    }

    // Around the call and not behind it: the shield event of Porting Lib has to begin with NeoForge's answer.
    @WrapOperation(method = "hurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;isDamageSourceBlocked(Lnet/minecraft/world/damagesource/DamageSource;)Z"))
    private boolean kilt$checkIsDamageBlocked(LivingEntity instance, DamageSource source, Operation<Boolean> original, @Share("shieldEvent") LocalRef<LivingShieldBlockEvent> shieldEvent) {
        shieldEvent.set(CommonHooks.onDamageBlock((LivingEntity) (Object) this, damageContainers.peek(), original.call(instance, source)));

        return shieldEvent.get().getBlocked();
    }

    @Inject(method = "hurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;hurtCurrentlyUsedShield(F)V"))
    private void kilt$setBlockedDamageToContainer(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir, @Share("shieldEvent") LocalRef<LivingShieldBlockEvent> shieldEvent) {
        damageContainers.peek().setBlockedDamage(shieldEvent.get());
    }

    @WrapOperation(method = "hurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;hurtCurrentlyUsedShield(F)V"))
    private void kilt$checkShouldHurtCurrentShield(LivingEntity instance, float damageAmount, Operation<Void> original, @Local(argsOnly = true) float amount, @Share("shieldEvent") LocalRef<LivingShieldBlockEvent> shieldEvent) {
        if (damageAmount != amount) {
            original.call(instance, damageAmount); // Ensure modded damage goes through instead of ours.
        } else if (shieldEvent.get().shieldDamage() > 0) {
            original.call(instance, shieldEvent.get().shieldDamage());
        }
    }

    @ModifyVariable(method = "hurt", at = @At(value = "STORE", ordinal = 1), ordinal = 2, order = 1100) // after Porting Lib, which puts in the number of its own event
    private float kilt$modifyTotalBlockedDamage(float blocked, @Local(argsOnly = true) float amount) {
        if (blocked != amount) {
            return blocked;
        }

        return damageContainers.peek().getBlockedDamage();
    }

    @Definition(id = "amount", local = @Local(type = float.class, ordinal = 0, argsOnly = true))
    @Expression("amount = @(0.0)")
    @ModifyExpressionValue(method = "hurt", at = @At("MIXINEXTRAS:EXPRESSION"))
    private float kilt$modifyTotalDamage(float original, @Share("shieldEvent") LocalRef<LivingShieldBlockEvent> shieldEvent) {
        if (original != 0.0) {
            return original;
        }

        return shieldEvent.get().getDamageContainer().getNewDamage();
    }

    @Definition(id = "bl", local = @Local(type = boolean.class, ordinal = 0))
    @Expression("bl = @(true)")
    @ModifyExpressionValue(method = "hurt", at = @At("MIXINEXTRAS:EXPRESSION"))
    private boolean kilt$checkIsDamageAmountFullyBlocked(boolean original, @Local(argsOnly = true) float damage) {
        return original && damage <= 0;
    }

    @Inject(method = "hurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/WalkAnimationState;setSpeed(F)V"))
    private void kilt$updateContainerWithVanillaChanges(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        damageContainers.peek().setNewDamage(amount); //update container with vanilla changes
    }

    @Inject(method = "hurt", at = @At(value = "RETURN", ordinal = 4))
    private void kilt$popContainerFromStack(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        damageContainers.pop();
    }

    @Inject(method = "hurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;actuallyHurt(Lnet/minecraft/world/damagesource/DamageSource;F)V", ordinal = 0))
    private void kilt$setContainerReductionByInvulnerability(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        damageContainers.peek().setReduction(DamageContainer.Reduction.INVULNERABILITY, this.lastHurt);
    }

    // The container counts, unless a mod for Fabric has put in another number than the game's.
    @WrapOperation(method = "hurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;actuallyHurt(Lnet/minecraft/world/damagesource/DamageSource;F)V", ordinal = 0))
    private void kilt$hurtByRestOfContainer(LivingEntity instance, DamageSource source, float damage, Operation<Void> original, @Local(argsOnly = true) float amount) {
        original.call(instance, source, damage == amount - this.lastHurt ? damageContainers.peek().getNewDamage() : damage);
    }

    @WrapOperation(method = "hurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;actuallyHurt(Lnet/minecraft/world/damagesource/DamageSource;F)V", ordinal = 1))
    private void kilt$hurtByContainer(LivingEntity instance, DamageSource source, float damage, Operation<Void> original, @Local(argsOnly = true) float amount) {
        original.call(instance, source, damage == amount ? damageContainers.peek().getNewDamage() : damage);
    }

    @Definition(id = "invulnerableTime", field = "Lnet/minecraft/world/entity/LivingEntity;invulnerableTime:I")
    @Expression("this.invulnerableTime = @(20)")
    @ModifyExpressionValue(method = "hurt", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int kilt$modifyPostAttackInvulnerabilityTicks(int original) {
        DamageContainer container = damageContainers.peek();

        if (original != 20) {
            return original;
        }

        return container.getPostAttackInvulnerabilityTicks();
    }

    @ModifyVariable(method = "hurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/damagesource/DamageSource;getEntity()Lnet/minecraft/world/entity/Entity;"), argsOnly = true)
    private float kilt$updateLocalAmountWithContainer(float original) {
        return damageContainers.peek().getNewDamage();
    }

    // In NeoForge every tamed animal fights for its owner, not only wolves.
    @Definition(id = "Wolf", type = Wolf.class)
    @Expression("? instanceof Wolf")
    @ModifyExpressionValue(method = "hurt", at = @At("MIXINEXTRAS:EXPRESSION"))
    private boolean kilt$creditOwnerOfTamedAnimal(boolean isWolf, @Local(ordinal = 0) Entity attacker) {
        if (!isWolf && attacker instanceof TamableAnimal animal && animal.isTame()) {
            this.lastHurtByPlayerTime = 100;
            this.lastHurtByPlayer = animal.getOwner() instanceof Player owner ? owner : null;
        }

        return isWolf;
    }

    @Inject(method = "hurt", at = @At("TAIL"))
    private void kilt$popDamageContainer(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        this.damageContainers.pop();
    }

    @WrapOperation(method = "checkTotemDeathProtection", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;is(Lnet/minecraft/world/item/Item;)Z", ordinal = 0))
    private boolean kilt$checkTotemEvent(ItemStack instance, Item item, Operation<Boolean> original, @Local(argsOnly = true) DamageSource source, @Local InteractionHand hand) {
        return original.call(instance, item) && CommonHooks.onLivingUseTotem((LivingEntity) (Object) this, source, instance, hand);
    }

    @WrapOperation(method = "checkTotemDeathProtection", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;removeAllEffects()Z"))
    private boolean kilt$removeTotemEffects(LivingEntity instance, Operation<Boolean> original) {
        var effects = this.activeEffects.values();
        var shouldUseCures = false;

        // Kilt: Mod compatibility :D
        for (MobEffectInstance effect : effects) {
            if (!effect.neoforge$getCures().contains(EffectCures.PROTECTED_BY_TOTEM)) {
                shouldUseCures = true;
                break;
            }
        }

        if (shouldUseCures || OpenHandler.isOpen())
            return instance.removeEffectsCuredBy(EffectCures.PROTECTED_BY_TOTEM);
        else
            return original.call(instance);
    }

    @Inject(method = "die", at = @At("HEAD"), cancellable = true)
    private void kilt$checkLivingDeath(DamageSource damageSource, CallbackInfo ci) {
        if (CommonHooks.onLivingDeath((LivingEntity) (Object) this, damageSource))
            ci.cancel();

        this.kilt$wasDeathHandledByUs = true;
    }

    @WrapOperation(method = "createWitherRose", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/GameRules;getBoolean(Lnet/minecraft/world/level/GameRules$Key;)Z"))
    private boolean kilt$checkCanMobGrief(GameRules instance, GameRules.Key<GameRules.BooleanValue> key, Operation<Boolean> original, @Local(argsOnly = true) LivingEntity entity) {
        return MobGriefing.decide(original.call(instance, key), EventHooks.canEntityGrief(this.level(), entity), this.level());
    }

    @WrapOperation(method = "createWitherRose", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;isAir()Z"))
    private boolean kilt$checkIsEmpty(BlockState instance, Operation<Boolean> original, @Local BlockPos pos) {
        return original.call(instance) || this.level().isEmptyBlock(pos);
    }

    // Looting Level and Capture Drops events handled by Porting Lib

    @ModifyArg(method = "dropExperience", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/ExperienceOrb;award(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/phys/Vec3;I)V"))
    private int kilt$modifyExperienceReward(int original) {
        return EventHooks.getExperienceDrop((LivingEntity) (Object) this, this.lastHurtByPlayer, original);
    }

    @Inject(method = "knockback", at = @At("HEAD"), cancellable = true)
    private void kilt$modifyKnockback(CallbackInfo ci, @Local(argsOnly = true, ordinal = 0) LocalDoubleRef strength, @Local(argsOnly = true, ordinal = 1) LocalDoubleRef x, @Local(argsOnly = true, ordinal = 2) LocalDoubleRef z) {
        var event = CommonHooks.onLivingKnockBack((LivingEntity) (Object) this, (float) strength.get(), x.get(), z.get());

        if (event.isCanceled())
            ci.cancel();

        strength.set(event.getStrength());
        x.set(event.getRatioX());
        z.set(event.getRatioZ());
    }

    @Inject(method = "onClimbable", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;is(Lnet/minecraft/tags/TagKey;)Z", ordinal = 0), cancellable = true)
    private void kilt$tryUseNeoLadderPos(CallbackInfoReturnable<Boolean> cir, @Local BlockState state, @Local BlockPos pos) {
        var ladderPos = CommonHooks.isLivingOnLadder(state, this.level(), pos, (LivingEntity) (Object) this);

        if (ladderPos.isPresent()) {
            this.lastClimbablePos = ladderPos;
            cir.setReturnValue(true);
        } else if (kilt$decidesOnClimbing(state)) {
            cir.setReturnValue(false);
        }
    }

    // A block of a mod that says no is no ladder, even when it is in the tag or a trap door. The game itself would ask only that.
    @Unique
    private static boolean kilt$decidesOnClimbing(BlockState state) {
        boolean isTrapDoor = state.getBlock() instanceof TrapDoorBlock;

        return (isTrapDoor || state.is(BlockTags.CLIMBABLE)) && KiltHelper.INSTANCE.hasMethodOverride(state.getBlock().getClass(), isTrapDoor ? TrapDoorBlock.class : IBlockExtension.class, "isLadder", BlockState.class, LevelReader.class, BlockPos.class, LivingEntity.class);
    }

    @Inject(method = "causeFallDamage", at = @At("HEAD"), cancellable = true)
    private void kilt$checkIfCancelledFallDamage(CallbackInfoReturnable<Boolean> cir, @Local(argsOnly = true, ordinal = 0) LocalFloatRef fallDistance, @Local(argsOnly = true, ordinal = 1) LocalFloatRef multiplier) {
        var values = CommonHooks.onLivingFall((LivingEntity) (Object) this, fallDistance.get(), multiplier.get());

        if (values == null) {
            cir.setReturnValue(false);
            return;
        }

        fallDistance.set(values[0]);
        multiplier.set(values[1]);
    }

    @WrapOperation(method = "playBlockFallSound", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;getSoundType()Lnet/minecraft/world/level/block/SoundType;"))
    private SoundType kilt$tryUseNeoFallSound(BlockState instance, Operation<SoundType> original) {
        if (KiltHelper.INSTANCE.hasMethodOverride(instance.getBlock().getClass(), IBlockExtension.class, "getSoundType", BlockState.class, LevelReader.class, BlockPos.class, Entity.class)) {
            return instance.getSoundType(this.level(), BlockPos.containing(this.getX(), this.getY() - 0.2F, this.getZ()), this);
        }

        return original.call(instance);
    }

    @Definition(id = "slots", local = @Local(type = EquipmentSlot[].class, argsOnly = true))
    @Expression("slots")
    @Inject(method = "doHurtEquipment", at = @At("MIXINEXTRAS:EXPRESSION"))
    private void kilt$useNeoArmorHurt(DamageSource damageSource, float damageAmount, EquipmentSlot[] slots, CallbackInfo ci, @Local int damage) {
        CommonHooks.onArmorHurt(damageSource, slots, damage, (LivingEntity) (Object) this);
    }

    @WrapWithCondition(method = "doHurtEquipment", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;hurtAndBreak(ILnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;)V"))
    private boolean kilt$cancelHurtAndBreak(ItemStack instance, int amount, LivingEntity entity, EquipmentSlot slot) {
        // TODO Kilt: i hate this. can we please try to make this more mod compatible.
        return false;
    }

    @Definition(id = "ServerPlayer", type = ServerPlayer.class)
    @Expression("this instanceof ServerPlayer")
    @Inject(method = "getDamageAfterMagicAbsorb", at = @At("MIXINEXTRAS:EXPRESSION"))
    private void kilt$reduceEffectDamageInContainer(DamageSource damageSource, float damageAmount, CallbackInfoReturnable<Float> cir, @Local(ordinal = 3) float reduced) {
        if (!this.damageContainers.isEmpty()) // a mod for Fabric may ask without a hit
            this.damageContainers.peek().setReduction(DamageContainer.Reduction.MOB_EFFECTS, reduced);
    }

    @ModifyExpressionValue(method = "getDamageAfterMagicAbsorb", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/damagesource/CombatRules;getDamageAfterMagicAbsorb(FF)F"))
    private float kilt$reduceEnchantDamageInContainer(float original) {
        if (!this.damageContainers.isEmpty())
            this.damageContainers.peek().setReduction(DamageContainer.Reduction.ENCHANTMENTS, this.damageContainers.peek().getNewDamage() - original);

        return original;
    }

    @ModifyReturnValue(method = "getDamageAfterMagicAbsorb", at = @At("RETURN"))
    private float kilt$rememberOwnMagicDamage(float left) {
        this.kilt$ownMagicDamage = left;
        return left;
    }

    // NeoForge keeps the damage in a container and has rewritten this method around it. The game hands a number from step to step, and mods
    // for Fabric change it on the way. So here both go along: each step begins with the number and ends with what the container has left.

    @Inject(method = "actuallyHurt", at = @At("HEAD"))
    private void kilt$makeMissingContainer(DamageSource damageSource, float damageAmount, CallbackInfo ci, @Share("ownContainer") LocalBooleanRef ownContainer) {
        // NeoForge expects the one of hurt(), but a mod for Fabric may come here without it.
        if (this.damageContainers.isEmpty()) {
            this.damageContainers.push(new DamageContainer(damageSource, damageAmount));
            ownContainer.set(true);
        }
    }

    @WrapOperation(method = "actuallyHurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getDamageAfterArmorAbsorb(Lnet/minecraft/world/damagesource/DamageSource;F)F"))
    private float kilt$tryReduceWithArmorAbsorb(LivingEntity instance, DamageSource damageSource, float damageAmount, Operation<Float> original) {
        DamageContainer container = this.kilt$containerWith(damageAmount);
        container.setReduction(DamageContainer.Reduction.ARMOR, damageAmount - original.call(instance, damageSource, damageAmount));

        return container.getNewDamage();
    }

    @WrapOperation(method = "actuallyHurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getDamageAfterMagicAbsorb(Lnet/minecraft/world/damagesource/DamageSource;F)F"))
    private float kilt$tryReduceWithMagicAbsorb(LivingEntity instance, DamageSource damageSource, float damageAmount, Operation<Float> original) {
        DamageContainer container = this.kilt$containerWith(damageAmount);

        this.kilt$setOwnMagicDamage(Float.NaN);
        this.kilt$followMagicDamage(original.call(instance, damageSource, damageAmount));

        return CommonHooks.onLivingDamagePre((LivingEntity) (Object) this, container);
    }

    @WrapOperation(method = "actuallyHurt", at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(FF)F"))
    private float kilt$doAbsorptionModification(float left, float none, Operation<Float> original, @Local(ordinal = 1) float damage) {
        DamageContainer container = this.kilt$containerWith(damage);
        container.setReduction(DamageContainer.Reduction.ABSORPTION, damage - original.call(left, none));

        return container.getNewDamage();
    }

    @Definition(id = "damageAmount", local = @Local(type = float.class, ordinal = 0, argsOnly = true))
    @Definition(id = "f", local = @Local(type = float.class, ordinal = 1))
    @Expression("f - damageAmount")
    @ModifyExpressionValue(method = "actuallyHurt", at = @At("MIXINEXTRAS:EXPRESSION"))
    private float kilt$useAbsorbedDamage(float original, @Local(ordinal = 1) float damage) {
        return Math.min(damage, this.damageContainers.peek().getReduction(DamageContainer.Reduction.ABSORPTION));
    }

    @ModifyArg(method = "actuallyHurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;setAbsorptionAmount(F)V"))
    private float kilt$clampAbsorptionAmount(float absorptionAmount) {
        return Math.max(absorptionAmount, 0);
    }

    // Absorption has paid its part already. The game takes it a second time, which NeoForge has removed: a mod may have saved some of it.
    @WrapWithCondition(method = "actuallyHurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;setAbsorptionAmount(F)V", ordinal = 1))
    private boolean kilt$keepRestOfAbsorption(LivingEntity instance, float absorptionAmount) {
        return false;
    }

    @Inject(method = "actuallyHurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;gameEvent(Lnet/minecraft/core/Holder;)V", shift = At.Shift.AFTER))
    private void kilt$callDamageTaken(DamageSource damageSource, float damageAmount, CallbackInfo ci) {
        this.onDamageTaken(this.damageContainers.peek());
    }

    // Also when nothing is left of the hit, where the game stops earlier
    @Inject(method = "actuallyHurt", at = @At("RETURN"), slice = @Slice(from = @At(value = "INVOKE", target = "Ljava/lang/Math;max(FF)F")))
    private void kilt$callLivingPostDamageEvent(DamageSource damageSource, float damageAmount, CallbackInfo ci) {
        CommonHooks.onLivingDamagePost((LivingEntity) (Object) this, this.damageContainers.peek());
    }

    @Inject(method = "actuallyHurt", at = @At("RETURN"))
    private void kilt$dropOwnContainer(DamageSource damageSource, float damageAmount, CallbackInfo ci, @Share("ownContainer") LocalBooleanRef ownContainer) {
        if (ownContainer.get())
            this.damageContainers.pop();
    }

    @Inject(method = "swing(Lnet/minecraft/world/InteractionHand;Z)V", at = @At("HEAD"), cancellable = true)
    private void kilt$checkStackSwing(InteractionHand hand, boolean updateSelf, CallbackInfo ci) {
        var stack = this.getItemInHand(hand);

        if (!stack.isEmpty() && stack.onEntitySwing((LivingEntity) (Object) this, hand))
            ci.cancel();
    }

    @Inject(method = "swapHandItems", at = @At("HEAD"), cancellable = true)
    private void kilt$callSwapHandItemsEvent(CallbackInfo ci, @Share("event") LocalRef<LivingSwapItemsEvent.Hands> event) {
        event.set(CommonHooks.onLivingSwapHandItems((LivingEntity) (Object) this));

        if (event.get().isCanceled())
            ci.cancel();
    }

    @WrapOperation(method = "swapHandItems", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;setItemSlot(Lnet/minecraft/world/entity/EquipmentSlot;Lnet/minecraft/world/item/ItemStack;)V"))
    private void kilt$changeHandItems(LivingEntity instance, EquipmentSlot slot, ItemStack itemStack, Operation<Void> original, @Share("event") LocalRef<LivingSwapItemsEvent.Hands> eventRef) {
        var event = eventRef.get();

        if (slot == EquipmentSlot.OFFHAND && !event.getItemSwappedToOffHand().equals(itemStack)) {
            itemStack = event.getItemSwappedToOffHand();
        } else if (slot == EquipmentSlot.MAINHAND && !event.getItemSwappedToMainHand().equals(itemStack)) {
            itemStack = event.getItemSwappedToMainHand();
        }

        original.call(instance, slot, itemStack);
    }

    @Inject(method = "jumpFromGround", at = @At("TAIL"))
    private void kilt$callJumpEvent(CallbackInfo ci) {
        CommonHooks.onLivingJump((LivingEntity) (Object) this);
    }

    @Definition(id = "add", method = "Lnet/minecraft/world/phys/Vec3;add(DDD)Lnet/minecraft/world/phys/Vec3;")
    @Expression("?.add(?, @(?), ?)")
    @ModifyExpressionValue(method = "jumpInLiquid", at = @At("MIXINEXTRAS:EXPRESSION"))
    private double kilt$adjustWithSwimSpeed(double original, @Local(argsOnly = true) TagKey<Fluid> fluidTag) {
        // aiStep() of NeoForge jumps in lava without the swim speed
        return fluidTag == FluidTags.LAVA ? original : original * this.getAttributeValue(NeoForgeMod.SWIM_SPEED);
    }

    @Definition(id = "add", method = "Lnet/minecraft/world/phys/Vec3;add(DDD)Lnet/minecraft/world/phys/Vec3;")
    @Expression("?.add(?, @(?), ?)")
    @ModifyExpressionValue(method = "goDownInWater", at = @At("MIXINEXTRAS:EXPRESSION"))
    private double kilt$sinkWithSwimSpeed(double original) {
        return original * this.getAttributeValue(NeoForgeMod.SWIM_SPEED);
    }

    @WrapOperation(method = "travel", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;isInWater()Z", ordinal = 0))
    private boolean kilt$checkIsInNeoFluidType(LivingEntity instance, Operation<Boolean> original, @Local FluidState fluidState) {
        return original.call(instance) || (instance.isInFluidType(fluidState) && fluidState.neo$getFluidType() != NeoForgeMod.LAVA_TYPE.value());
    }

    @Inject(method = "travel", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getY()D", ordinal = 0), cancellable = true)
    private void kilt$moveInFluidType(Vec3 travelVector, CallbackInfo ci, @Local FluidState fluidState, @Local(ordinal = 0) double gravity) {
        if (this.isInWater() || this.isInFluidType(fluidState) && !this.moveInFluid(fluidState, travelVector, gravity))
            return;

        // The fluid has moved the entity in its own way. This is all that is left to do after it.
        this.calculateEntityAnimation(this instanceof FlyingAnimal);
        ci.cancel();
    }

    @ModifyVariable(method = "travel", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;moveRelative(FLnet/minecraft/world/phys/Vec3;)V", ordinal = 0), ordinal = 1)
    private float kilt$adjustMovementToSwimSpeed(float original) {
        return original * (float) this.getAttributeValue(NeoForgeMod.SWIM_SPEED);
    }

    @WrapOperation(method = "travel", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/Block;getFriction()F"))
    private float kilt$tryUseNeoFriction(Block instance, Operation<Float> original) {
        var pos = this.getBlockPosBelowThatAffectsMyMovement();
        var state = this.level().getBlockState(pos);
        if (KiltHelper.INSTANCE.hasMethodOverrideWithReturnType(state.getBlock().getClass(), IBlockExtension.class, "getFriction", float.class, BlockState.class, LevelReader.class, BlockPos.class, Entity.class)) {
            return state.getFriction(this.level(), pos, this);
        }

        return original.call(instance);
    }

    @Definition(id = "getInBlockState", method = "Lnet/minecraft/world/entity/LivingEntity;getInBlockState()Lnet/minecraft/world/level/block/state/BlockState;")
    @Definition(id = "is", method = "Lnet/minecraft/world/level/block/state/BlockState;is(Lnet/minecraft/world/level/block/Block;)Z")
    @Definition(id = "SCAFFOLDING", field = "Lnet/minecraft/world/level/block/Blocks;SCAFFOLDING:Lnet/minecraft/world/level/block/Block;")
    @Expression("this.getInBlockState().is(SCAFFOLDING)")
    @WrapOperation(method = "handleOnClimbable", at = @At("MIXINEXTRAS:EXPRESSION"))
    private boolean kilt$checkIsScaffolding(BlockState instance, Block block, Operation<Boolean> original) {
        return original.call(instance, block) || instance.isScaffolding((LivingEntity) (Object) this);
    }

    @WrapOperation(method = "collectEquipmentChanges", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;equipmentHasChanged(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)Z"))
    private boolean kilt$callEquipmentChangeEvent(LivingEntity instance, ItemStack oldItem, ItemStack newItem, Operation<Boolean> original, @Local EquipmentSlot slot) {
        var result = original.call(instance, oldItem, newItem);
        if (result) {
            NeoForge.EVENT_BUS.post(new LivingEquipmentChangeEvent((LivingEntity) (Object) this, slot, oldItem, newItem));
        }

        return result;
    }

    @Inject(method = "aiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;isInLava()Z", ordinal = 0))
    private void kilt$storeFluidType(CallbackInfo ci, @Share("fluidType") LocalRef<FluidType> fluidTypeRef) {
        fluidTypeRef.set(this.getMaxHeightFluidType());
    }

    @WrapOperation(method = "aiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getFluidHeight(Lnet/minecraft/tags/TagKey;)D", ordinal = 1))
    private double kilt$tryUseFluidTypeHeight(LivingEntity instance, TagKey tagKey, Operation<Double> original, @Share("fluidType") LocalRef<FluidType> fluidTypeRef) {
        var fluidType = fluidTypeRef.get();

        if (!fluidType.isAir()) {
            return instance.getFluidTypeHeight(fluidType);
        }

        return original.call(instance, tagKey);
    }

    @Definition(id = "getFluidJumpThreshold", method = "Lnet/minecraft/world/entity/LivingEntity;getFluidJumpThreshold()D")
    @Expression("? = this.getFluidJumpThreshold()")
    @Inject(method = "aiStep", at = @At(value = "MIXINEXTRAS:EXPRESSION", shift = At.Shift.AFTER))
    private void kilt$storeFluidHeightAndJumpThresholds(CallbackInfo ci, @Local(ordinal = 3) double d3, @Local(ordinal = 4) double d4, @Share("fluidHeight") LocalDoubleRef fluidHeightRef, @Share("fluidJumpThreshold") LocalDoubleRef fluidJumpThresholdRef) {
        fluidHeightRef.set(d3);
        fluidJumpThresholdRef.set(d4);
    }

    // like this
    @Inject(method = "aiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;onGround()Z", ordinal = 2))
    private void kilt$handleFluidTypeJump(CallbackInfo ci, @Share("fluidType") LocalRef<FluidType> fluidTypeRef, @Share("fluidHeight") LocalDoubleRef fluidHeightRef, @Share("fluidJumpThreshold") LocalDoubleRef fluidJumpThresholdRef) {
        var fluidType = fluidTypeRef.get();
        if (fluidType == null)
            fluidType = this.getMaxHeightFluidType();

        if (!(fluidType.isAir() || this.onGround() && !(fluidHeightRef.get() > fluidJumpThresholdRef.get()))) {
            this.jumpInFluid(fluidType);
        }
    }

    @Definition(id = "noJumpDelay", field = "Lnet/minecraft/world/entity/LivingEntity;noJumpDelay:I")
    @Expression("this.noJumpDelay == 0")
    @ModifyExpressionValue(method = "aiStep", at = @At("MIXINEXTRAS:EXPRESSION"))
    private boolean kilt$preventJumpGroundIfInFluid(boolean original, @Share("fluidType") LocalRef<FluidType> fluidTypeRef, @Share("fluidHeight") LocalDoubleRef fluidHeightRef, @Share("fluidJumpThreshold") LocalDoubleRef fluidJumpThresholdRef) {
        var fluidType = fluidTypeRef.get();
        if (fluidType == null)
            fluidType = this.getMaxHeightFluidType();

        if (fluidType.isAir() || this.onGround() && !(fluidHeightRef.get() > fluidJumpThresholdRef.get())) {
            return original;
        }

        return false;
    }

    @WrapOperation(method = "aiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;jumpInLiquid(Lnet/minecraft/tags/TagKey;)V"))
    private void kilt$checkIfFluidTypeIsActuallyType(LivingEntity instance, TagKey<Fluid> fluidTag, Operation<Void> original, @Share("fluidType") LocalRef<FluidType> fluidTypeRef) {
        FluidType type = fluidTag == FluidTags.WATER ? NeoForgeMod.WATER_TYPE.value() : fluidTag == FluidTags.LAVA ? NeoForgeMod.LAVA_TYPE.value() : null;

        // An entity of a mod may jump in its own way in every fluid. Mob has NeoForge's method only for mods, so there it is no answer.
        if (type != null && (instance.getFluidHeight(fluidTag) <= 0 || KiltHelper.INSTANCE.hasMethodOverride(instance.getClass(), instance instanceof Mob ? Mob.class : ILivingEntityExtension.class, "jumpInFluid", FluidType.class))) {
            instance.jumpInFluid(type);
        } else {
            original.call(instance, fluidTag);
        }
    }

    @Definition(id = "itemStack", local = @Local(type = ItemStack.class))
    @Definition(id = "is", method = "Lnet/minecraft/world/item/ItemStack;is(Lnet/minecraft/world/item/Item;)Z")
    @Definition(id = "ELYTRA", field = "Lnet/minecraft/world/item/Items;ELYTRA:Lnet/minecraft/world/item/Item;")
    @Expression("itemStack.is(ELYTRA)")
    @WrapOperation(method = "updateFallFlying", at = @At("MIXINEXTRAS:EXPRESSION"))
    private boolean kilt$checkCanElytraFly(ItemStack instance, Item item, Operation<Boolean> original) {
        return original.call(instance, item) || instance.canElytraFly((LivingEntity) (Object) this);
    }

    @WrapOperation(method = "updateFallFlying", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ElytraItem;isFlyEnabled(Lnet/minecraft/world/item/ItemStack;)Z"))
    private boolean kilt$tryHandleFly(ItemStack elytraStack, Operation<Boolean> original, @Local LocalBooleanRef flag) {
        if (elytraStack.getItem() != Items.ELYTRA && elytraStack.canElytraFly((LivingEntity) (Object) this)) {
            flag.set(elytraStack.elytraFlightTick((LivingEntity) (Object) this, this.fallFlyTicks));
            return false;
        }

        return original.call(elytraStack);
    }

    @ModifyExpressionValue(method = "updatingUsingItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getItemInHand(Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/item/ItemStack;", ordinal = 0))
    private ItemStack kilt$tryUseContinueHook(ItemStack original) {
        if (CommonHooks.canContinueUsing(this.useItem, original)) {
            this.useItem = original;
        }

        return original;
    }

    @Inject(method = "updateUsingItem", at = @At("HEAD"))
    private void kilt$callItemUseTickEvent(ItemStack usingItem, CallbackInfo ci) {
        if (!usingItem.isEmpty())
            this.useItemRemaining = EventHooks.onItemUseTick((LivingEntity) (Object) this, usingItem, this.getUseItemRemainingTicks());
    }

    @WrapWithCondition(method = "updateUsingItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;onUseTick(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;I)V"))
    private boolean kilt$checkStillHasRemainingTicks(ItemStack instance, Level level, LivingEntity livingEntity, int count) {
        return this.getUseItemRemainingTicks() > 0;
    }

    @WrapOperation(method = "updateUsingItem", at = @At(value = "FIELD", target = "Lnet/minecraft/world/entity/LivingEntity;useItemRemaining:I", opcode = Opcodes.GETFIELD))
    private int kilt$clampIfBelowZero(LivingEntity instance, Operation<Integer> original) {
        int value = original.call(instance);

        return Math.max(value, 0);
    }

    @Inject(method = "startUsingItem", at = @At("HEAD"))
    private void kilt$storeCurrentUseItem(InteractionHand hand, CallbackInfo ci, @Share("useItem") LocalRef<ItemStack> useItemRef) {
        useItemRef.set(this.useItem);
    }

    @WrapOperation(method = "startUsingItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getUseDuration(Lnet/minecraft/world/entity/LivingEntity;)I"))
    private int kilt$tryStartUsingItem(ItemStack instance, LivingEntity entity, Operation<Integer> original, @Cancellable CallbackInfo ci, @Local(argsOnly = true) InteractionHand hand, @Share("useItem") LocalRef<ItemStack> useItemRef) {
        int duration = EventHooks.onItemUseStart(entity, instance, hand, original.call(instance, entity));

        if (duration < 0) {
            ci.cancel();
            this.useItem = useItemRef.get();
            return 0;
        }

        return duration;
    }

    @WrapOperation(method = "completeUsingItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;finishUsingItem(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack kilt$tryFinishUsingItem(ItemStack instance, Level level, LivingEntity livingEntity, Operation<ItemStack> original) {
        return EventHooks.onItemUseFinish(livingEntity, instance.copy(), livingEntity.getUseItemRemainingTicks(), original.call(instance, level, livingEntity));
    }

    @WrapOperation(method = "releaseUsingItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;releaseUsing(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;I)V"))
    private void kilt$checkShouldStopUsingItem(ItemStack instance, Level level, LivingEntity livingEntity, int timeLeft, Operation<Void> original) {
        if (!EventHooks.onUseItemStop(livingEntity, instance, timeLeft)) {
            ItemStack copy = livingEntity instanceof Player ? instance.copy() : null;
            original.call(instance, level, livingEntity, timeLeft);

            if (copy != null && instance.isEmpty()) {
                EventHooks.onPlayerDestroyItem((Player) livingEntity, copy, livingEntity.getUsedItemHand());
            }
        }
    }

    @Inject(method = "stopUsingItem", at = @At("HEAD"))
    private void kilt$tryStopUsingItem(CallbackInfo ci) {
        if (this.isUsingItem() && !this.useItem.isEmpty())
            this.useItem.onStopUsing((LivingEntity) (Object) this, this.useItemRemaining);
    }

    @Definition(id = "item", local = @Local(type = Item.class))
    @Definition(id = "getUseAnimation", method = "Lnet/minecraft/world/item/Item;getUseAnimation(Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/item/UseAnim;")
    @Definition(id = "BLOCK", field = "Lnet/minecraft/world/item/UseAnim;BLOCK:Lnet/minecraft/world/item/UseAnim;")
    @Expression("item.getUseAnimation(?) != BLOCK")
    @ModifyExpressionValue(method = "isBlocking", at = @At("MIXINEXTRAS:EXPRESSION"))
    private boolean kilt$checkCanPerformAction(boolean original) {
        if (this.useItem.canPerformAction(ItemAbilities.SHIELD_BLOCK))
            return false;

        // In NeoForge the ability alone makes a shield. A mod for Fabric has nothing but the animation to say it with.
        return original || KiltLoader.Companion.getInstance().hasMod(BuiltInRegistries.ITEM.getKey(this.useItem.getItem()).getNamespace());
    }

    // The rest of the bed checks are implemented via Fabric API.

    @ModifyReturnValue(method = "checkBedExists", at = @At("RETURN"))
    private boolean kilt$checkBedExists(boolean hasBed) {
        return EventHooks.canEntityContinueSleeping((LivingEntity) (Object) this, hasBed ? null : Player.BedSleepingProblem.NOT_POSSIBLE_HERE);
    }

    @ModifyReturnValue(method = "getProjectile", at = @At("RETURN"))
    private ItemStack kilt$tryGetProjectileStack(ItemStack original, @Local(argsOnly = true) ItemStack weapon) {
        return CommonHooks.getProjectile((LivingEntity) (Object) this, weapon, original);
    }

    @WrapOperation(method = "eat(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/item/ItemStack;", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;get(Lnet/minecraft/core/component/DataComponentType;)Ljava/lang/Object;"))
    private Object kilt$tryGetFoodProperties(ItemStack instance, DataComponentType dataComponentType, Operation<Object> original) {
        if (KiltHelper.INSTANCE.hasMethodOverride(instance.getItem().getClass(), Item.class, "getFoodProperties", ItemStack.class, LivingEntity.class)) {
            return instance.getFoodProperties((LivingEntity) (Object) this);
        }

        return original.call(instance, dataComponentType);
    }

    @Override
    public boolean removeEffectsCuredBy(EffectCure cure) {
        if (this.level().isClientSide)
            return false;

        boolean ret = false;
        Iterator<MobEffectInstance> itr = this.activeEffects.values().iterator();

        while (itr.hasNext()) {
            MobEffectInstance effect = itr.next();

            if (effect.neoforge$getCures().contains(cure) && !EventHooks.onEffectRemoved((LivingEntity) (Object) this, effect, cure)) {
                this.onEffectRemoved(effect);
                itr.remove();
                ret = true;
                this.effectsDirty = true;
            }
        }

        return ret;
    }

    @Override
    public boolean shouldRiderFaceForward(Player player) {
        return (Object) this instanceof Pig;
    }

    @Inject(method = "getEquipmentSlotForItem", at = @At("HEAD"), cancellable = true)
    private void kilt$tryUseModdedSlot(ItemStack stack, CallbackInfoReturnable<EquipmentSlot> cir) {
        EquipmentSlot slot = stack.getEquipmentSlot();

        if (slot != null)
            cir.setReturnValue(slot);
    }

    @ModifyReturnValue(method = "canDisableShield", at = @At("RETURN"))
    private boolean kilt$checkCanDisableShield(boolean original) {
        if (KiltHelper.INSTANCE.hasMethodOverride(this.getMainHandItem().getItem().getClass(), Item.class, "canDisableShield", ItemStack.class, ItemStack.class, LivingEntity.class, LivingEntity.class)) {
            return this.getMainHandItem().canDisableShield(this.useItem, (LivingEntity) (Object) this, (LivingEntity) (Object) this);
        }

        return original;
    }

    @Unique private boolean kilt$wasDeathHandledByUs;

    @Override
    public boolean kilt$wasDeathHandledByUs() {
        return this.kilt$wasDeathHandledByUs;
    }
}
