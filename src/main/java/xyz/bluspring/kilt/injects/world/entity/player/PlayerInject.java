// TRACKED HASH: da42f0fcd542552388a5aff060abf470c54f9f10
// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.world.entity.player;

import java.util.Collection;
import java.util.LinkedList;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Predicate;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import com.llamalad7.mixinextras.sugar.ref.LocalFloatRef;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.common.damagesource.IScalingFunction;
import net.neoforged.neoforge.common.extensions.IBlockExtension;
import net.neoforged.neoforge.common.extensions.IItemExtension;
import net.neoforged.neoforge.common.extensions.IPlayerExtension;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;
import net.neoforged.neoforge.event.entity.player.PlayerXpEvent;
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
import xyz.bluspring.kilt.helpers.mixin.CreateStatic;
import xyz.bluspring.kilt.helpers.mixin.Forwarder;
import xyz.bluspring.kilt.injections.world.entity.player.PlayerInjection;
import xyz.bluspring.kilt.mixin.EntityAccessor;
import xyz.bluspring.kilt.util.KiltHelper;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.stats.Stats;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.scores.Team;

@Mixin(Player.class)
public abstract class PlayerInject extends LivingEntity implements IPlayerExtension, PlayerInjection {
    @Shadow public abstract float getDestroySpeed(BlockState state);
    @Shadow @Final private Abilities abilities;
    @Shadow public abstract void resetAttackStrengthTicker();
    @Shadow public abstract void giveExperienceLevels(int levels);
    @Shadow public abstract double entityInteractionRange();
    @Shadow public int experienceLevel;
    @Shadow public abstract @Nullable ItemEntity drop(ItemStack itemStack, boolean includeThrowerName);

    @CreateStatic
    private static final String PERSISTED_NBT_TAG = PlayerInjection.PERSISTED_NBT_TAG;

    @Unique private final Collection<MutableComponent> prefixes = new LinkedList<>();
    @Unique private final Collection<MutableComponent> suffixes = new LinkedList<>();
    @Unique @Nullable private Pose forcedPose;
    @Unique private long lastDayTimeTick = -1L;

    protected PlayerInject(EntityType<? extends LivingEntity> entityType, Level level) {
        super(entityType, level);
    }

    // Kilt TODO: fix
    @ModifyReturnValue(method = "createAttributes", at = @At("RETURN"))
    private static AttributeSupplier.Builder kilt$appendNeoCreativeFlightAttribute(AttributeSupplier.Builder original) {
        return original
            .add(NeoForgeMod.CREATIVE_FLIGHT);
    }

    /*@Inject(method = "tick", at = @At("HEAD")) // Kilt: handled by Porting Lib
    public void kilt$playerTickStart(CallbackInfo ci) {
        EventHooks.firePlayerTickPre((Player) (Object) this);
    }*/

    @ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;isDay()Z", ordinal = 0))
    private boolean kilt$checkShouldEntityContinueSleeping(boolean original) {
        return !EventHooks.canEntityContinueSleeping(this, original ? Player.BedSleepingProblem.NOT_POSSIBLE_NOW : null);
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;awardStat(Lnet/minecraft/resources/ResourceLocation;)V"))
    private void kilt$advanceRestStatIfCorrectDaytimeAdvance(Player instance, ResourceLocation resourceLocation, Operation<Void> original) {
        if (resourceLocation.equals(Stats.TIME_SINCE_REST)) {
            if (this.level().getDayTimeFraction() >= 0 && this.level().getDayTimeFraction() < 1 && this.lastDayTimeTick == this.level().getDayTime() && this.level().getGameRules().getRule(GameRules.RULE_DAYLIGHT).get())
                return;

            this.lastDayTimeTick = this.level().getDayTime();
        }

        original.call(instance, resourceLocation);
    }

    /*@Inject(method = "tick", at = @At("TAIL")) // Kilt: handled by Porting Lib
    public void kilt$playerTickEnd(CallbackInfo ci) {
        EventHooks.firePlayerTickPost((Player) (Object) this);
    }*/

    @Inject(method = "updatePlayerPose", at = @At("HEAD"), cancellable = true)
    private void kilt$useForcedPose(CallbackInfo ci) {
        if (forcedPose != null) {
            this.setPose(forcedPose);
            ci.cancel();
        }
    }

    @Inject(method = "die", at = @At("HEAD"), cancellable = true)
    private void kilt$checkShouldDie(DamageSource damageSource, CallbackInfo ci) {
        if (CommonHooks.onLivingDeath(this, damageSource)) {
            ci.cancel();
        }
    }

    @WrapOperation(method = "drop(Lnet/minecraft/world/item/ItemStack;Z)Lnet/minecraft/world/entity/item/ItemEntity;", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;drop(Lnet/minecraft/world/item/ItemStack;ZZ)Lnet/minecraft/world/entity/item/ItemEntity;"))
    private ItemEntity kilt$checkPlayerTossEvent(Player instance, ItemStack itemStack, boolean dropAround, boolean includeName, Operation<ItemEntity> original) {
        return CommonHooks.kilt$onPlayerTossEvent(instance, () -> original.call(instance, itemStack, dropAround, includeName));
    }

    @Unique private final AtomicReference<BlockPos> kilt$dugBlockPos = new AtomicReference<>();

    @Override
    public float getDigSpeed(BlockState blockState, @Nullable BlockPos blockPos) {
        if (blockPos != null)
            this.kilt$dugBlockPos.set(blockPos);
        return this.getDestroySpeed(blockState);
    }

    @Forwarder("getDestroySpeed")
    private float kilt$forwardDestroySpeed(BlockState blockState) {
        return this.getDigSpeed(blockState, this.kilt$dugBlockPos.get());
    }

    @Override
    public void kilt$storeDugBlockPos(BlockPos pos) {
        this.kilt$dugBlockPos.set(pos);
    }

    @ModifyReturnValue(at = @At("RETURN"), method = "getDestroySpeed")
    public float kilt$modifyBreakSpeed(float original, @Local(argsOnly = true) BlockState state) {
        var blockPos = this.kilt$dugBlockPos.getAndSet(null);

        if (blockPos != null)
            return EventHooks.getBreakSpeed((Player) (Object) this, state, original, blockPos);
        return original;
    }

    @Override
    public boolean hasCorrectToolForDrops(BlockState state, Level level, BlockPos pos) {
        return EventHooks.doPlayerHarvestCheck((Player) (Object) this, state, level, pos);
    }

    @Inject(method = "hurt", at = @At("HEAD"))
    private void kilt$storeOriginalAmount(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir, @Share("originalAmount") LocalFloatRef amountRef) {
        amountRef.set(amount);
    }

    @Definition(id = "amount", local = @Local(type = float.class, argsOnly = true))
    @Expression("amount == 0.0")
    @Inject(method = "hurt", at = @At("MIXINEXTRAS:EXPRESSION"))
    private void kilt$modifyAccountToScale(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir, @Local LocalFloatRef amountRef, @Share("originalAmount") LocalFloatRef originalAmountRef) {
        var scalingFunction = source.type().scaling().getScalingFunction();

        // Just handle it normally.
        if (scalingFunction == IScalingFunction.DEFAULT)
            return;

        var scaled = scalingFunction.scaleDamage(source, (Player) (Object) this, originalAmountRef.get(), this.level().getDifficulty());
        amountRef.set(Math.max(0, scaled));
    }

    @Definition(id = "useItem", field = "Lnet/minecraft/world/entity/player/Player;useItem:Lnet/minecraft/world/item/ItemStack;")
    @Definition(id = "is", method = "Lnet/minecraft/world/item/ItemStack;is(Lnet/minecraft/world/item/Item;)Z")
    @Definition(id = "SHIELD", field = "Lnet/minecraft/world/item/Items;SHIELD:Lnet/minecraft/world/item/Item;")
    @Expression("this.useItem.is(SHIELD)")
    @ModifyExpressionValue(method = "hurtCurrentlyUsedShield", at = @At("MIXINEXTRAS:EXPRESSION"))
    private boolean kilt$checkCanBeShield(boolean original) {
        return original || this.useItem.canPerformAction(ItemAbilities.SHIELD_BLOCK);
    }

    @WrapOperation(method = "hurtCurrentlyUsedShield", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;hurtAndBreak(ILnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;)V"))
    private void kilt$checkHurtAndDestroyItem(ItemStack instance, int amount, LivingEntity entity, EquipmentSlot slot, Operation<Void> original, @Local InteractionHand hand) {
        var currentAmount = instance.getCount();
        original.call(instance, amount, entity, slot);

        if (currentAmount != instance.getCount()) {
            // Assume that it's been broken.
            EventHooks.onPlayerDestroyItem((Player) (Object) this, instance, hand);
            this.stopUsingItem(); // Neo fixes MC-168573 here.
        }
    }

    // The game has a second version of this method for players, so this goes with the first one, in LivingEntityInject.

    @Inject(method = "actuallyHurt", at = @At("HEAD"))
    private void kilt$makeMissingContainer(DamageSource damageSource, float damageAmount, CallbackInfo ci, @Share("ownContainer") LocalBooleanRef ownContainer) {
        if (this.kilt$getDamageContainers().isEmpty()) {
            this.kilt$getDamageContainers().push(new DamageContainer(damageSource, damageAmount));
            ownContainer.set(true);
        }
    }

    @WrapOperation(method = "actuallyHurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;getDamageAfterArmorAbsorb(Lnet/minecraft/world/damagesource/DamageSource;F)F"))
    private float kilt$tryReduceWithArmorAbsorb(Player instance, DamageSource damageSource, float damageAmount, Operation<Float> original) {
        DamageContainer container = this.kilt$containerWith(damageAmount);
        container.setReduction(DamageContainer.Reduction.ARMOR, damageAmount - original.call(instance, damageSource, damageAmount));

        return container.getNewDamage();
    }

    @WrapOperation(method = "actuallyHurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;getDamageAfterMagicAbsorb(Lnet/minecraft/world/damagesource/DamageSource;F)F"))
    private float kilt$tryReduceWithMagicAbsorb(Player instance, DamageSource damageSource, float damageAmount, Operation<Float> original) {
        DamageContainer container = this.kilt$containerWith(damageAmount);

        this.kilt$setOwnMagicDamage(Float.NaN);
        this.kilt$followMagicDamage(original.call(instance, damageSource, damageAmount));

        return CommonHooks.onLivingDamagePre(this, container);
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
        return Math.min(damage, this.kilt$getDamageContainers().peek().getReduction(DamageContainer.Reduction.ABSORPTION));
    }

    @ModifyArg(method = "actuallyHurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;setAbsorptionAmount(F)V"))
    private float kilt$clampAbsorptionAmount(float absorptionAmount) {
        return Math.max(absorptionAmount, 0);
    }

    @Inject(method = "actuallyHurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;gameEvent(Lnet/minecraft/core/Holder;)V", shift = At.Shift.AFTER))
    private void kilt$callDamageTaken(DamageSource damageSource, float damageAmount, CallbackInfo ci) {
        this.onDamageTaken(this.kilt$getDamageContainers().peek());
    }

    @Inject(method = "actuallyHurt", at = @At("RETURN"), slice = @Slice(from = @At(value = "INVOKE", target = "Ljava/lang/Math;max(FF)F")))
    private void kilt$callLivingPostDamageEvent(DamageSource damageSource, float damageAmount, CallbackInfo ci) {
        CommonHooks.onLivingDamagePost(this, this.kilt$getDamageContainers().peek());
    }

    @Inject(method = "actuallyHurt", at = @At("RETURN"))
    private void kilt$dropOwnContainer(DamageSource damageSource, float damageAmount, CallbackInfo ci, @Share("ownContainer") LocalBooleanRef ownContainer) {
        if (ownContainer.get())
            this.kilt$getDamageContainers().pop();
    }

    @Inject(method = "interactOn", at = @At(value = "RETURN", ordinal = 1))
    private void kilt$callPlayerDestroyItem(Entity entityToInteractOn, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir, @Local(ordinal = 0) ItemStack stack, @Local(ordinal = 1) ItemStack stack2) {
        if (!this.abilities.instabuild && stack.isEmpty()) {
            EventHooks.onPlayerDestroyItem((Player) (Object) this, stack2, hand);
        }
    }

    @Inject(method = "interactOn", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;setItemInHand(Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/item/ItemStack;)V"))
    private void kilt$callPlayerDestroyItem(Entity entityToInteractOn, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir, @Local(ordinal = 1) ItemStack stack) {
        EventHooks.onPlayerDestroyItem((Player) (Object) this, stack, hand);
    }

    @Inject(method = "attack", at = @At("HEAD"), cancellable = true)
    private void kilt$checkPlayerTargetAttack(Entity target, CallbackInfo ci) {
        if (!CommonHooks.onPlayerAttackTarget((Player) (Object) this, target))
            ci.cancel();
    }

    @WrapWithCondition(method = "attack", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;resetAttackStrengthTicker()V"))
    private boolean kilt$avoidStrengthTickerReset(Player instance) {
        return false;
    }

    // Right behind the game's own conditions and before Porting Lib, so that its event begins with NeoForge's answer
    @ModifyVariable(method = "attack", at = @At("STORE"), ordinal = 2, order = 900)
    private boolean kilt$handleCriticalHitEvent(boolean original, @Share(value = "critEvent", namespace = "kilt") LocalRef<CriticalHitEvent> critEvent, @Local(argsOnly = true) Entity target) {
        critEvent.set(CommonHooks.fireCriticalHit((Player) (Object) this, target, original, original ? 1.5F : 1.0F));
        return critEvent.get().isCriticalHit();
    }

    @Expression("1.5")
    @ModifyExpressionValue(method = "attack", at = @At("MIXINEXTRAS:EXPRESSION"), slice = @Slice(from = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/Item;getAttackDamageBonus(Lnet/minecraft/world/entity/Entity;FLnet/minecraft/world/damagesource/DamageSource;)F"), to = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;onGround()Z", ordinal = 1)))
    private float kilt$useDamageMultiplier(float original, @Share(value = "critEvent", namespace = "kilt") LocalRef<CriticalHitEvent> critEvent) {
        return critEvent.get().isCriticalHit() ? critEvent.get().getDamageMultiplier() : original;
    }

    // Only where the game decides on sweeping. It asks for a critical hit in other places as well.
    @Definition(id = "bl3", local = @Local(type = boolean.class, ordinal = 2))
    @Expression("bl3 == false")
    @ModifyExpressionValue(method = "attack", at = @At("MIXINEXTRAS:EXPRESSION"), slice = @Slice(from = @At(value = "FIELD", target = "Lnet/minecraft/world/entity/player/Player;walkDistO:F"), to = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;onGround()Z", ordinal = 1)))
    private boolean kilt$checkShouldHandleSweepingCrit(boolean original, @Share(value = "critEvent", namespace = "kilt") LocalRef<CriticalHitEvent> critEvent) {
        return original || !critEvent.get().disableSweep();
    }

    @Definition(id = "itemStack2", local = @Local(type = ItemStack.class, ordinal = 1))
    @Definition(id = "getItem", method = "Lnet/minecraft/world/item/ItemStack;getItem()Lnet/minecraft/world/item/Item;")
    @Definition(id = "SwordItem", type = SwordItem.class)
    @Expression("itemStack2.getItem() instanceof SwordItem")
    @ModifyExpressionValue(method = "attack", at = @At("MIXINEXTRAS:EXPRESSION"))
    private boolean kilt$checkCanPerformSwordSweep(boolean original, @Local(ordinal = 1) ItemStack stack) {
        if (original == stack.getItem() instanceof SwordItem && KiltHelper.INSTANCE.hasMethodOverride(stack.getItem().getClass(), IItemExtension.class, "canPerformAction", ItemStack.class, ItemAbility.class)) {
            return stack.canPerformAction(ItemAbilities.SWORD_SWEEP);
        }

        return original;
    }

    @Definition(id = "j", local = @Local(type = float.class, ordinal = 4))
    @Expression("j = 0.0")
    @ModifyVariable(method = "attack", at = @At("MIXINEXTRAS:EXPRESSION"), ordinal = 3)
    private boolean kilt$checkCanUseSweepEvent(boolean isSweeping, @Local(argsOnly = true) Entity entity) {
        return CommonHooks.fireSweepAttack((Player) (Object) this, entity, isSweeping).isSweeping();
    }

    @WrapOperation(method = "attack", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/AABB;inflate(DDD)Lnet/minecraft/world/phys/AABB;"))
    private AABB kilt$tryUseSweepHitBoxOfItem(AABB instance, double x, double y, double z, Operation<AABB> original, @Local(argsOnly = true) Entity entity, @Local(ordinal = 0) ItemStack stack) {
        if (KiltHelper.INSTANCE.hasMethodOverride(stack.getItem().getClass(), IItemExtension.class, "getSweepHitBox", ItemStack.class, Player.class, Entity.class)) {
            return stack.getSweepHitBox((Player) (Object) this, entity);
        }

        return original.call(instance, x, y, z);
    }

    @ModifyExpressionValue(method = "attack", at = @At(value = "CONSTANT", args = "doubleValue=9.0"))
    private double kilt$sweepAsFarAsPlayerReaches(double original) {
        return original == 9.0 ? Mth.square(this.entityInteractionRange()) : original;
    }

    @Definition(id = "entity", local = @Local(type = Entity.class, argsOnly = true))
    @Definition(id = "EnderDragonPart", type = EnderDragonPart.class)
    @Expression("entity instanceof EnderDragonPart")
    @WrapOperation(method = "attack", at = @At("MIXINEXTRAS:EXPRESSION"))
    private boolean kilt$trySetAttackedMultipartEntity(Object object, Operation<Boolean> original, @Local(ordinal = 1) LocalRef<Entity> entity) {
        if (original.call(object))
            return true;

        if (object instanceof PartEntity<?> partEntity) {
            entity.set(partEntity.getParent());
        }

        return false;
    }

    @Definition(id = "level", method = "Lnet/minecraft/world/entity/player/Player;level()Lnet/minecraft/world/level/Level;")
    @Definition(id = "ServerLevel", type = ServerLevel.class)
    @Expression("this.level() instanceof ServerLevel")
    @Inject(method = "attack", at = @At("MIXINEXTRAS:EXPRESSION"))
    private void kilt$storeStackCopy(Entity target, CallbackInfo ci, @Share("copy") LocalRef<ItemStack> copy, @Local(ordinal = 0) ItemStack stack) {
        copy.set(stack.copy());
    }

    @Inject(method = "attack", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;setItemInHand(Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/item/ItemStack;)V"))
    private void kilt$callPlayerDestroyItem(Entity target, CallbackInfo ci, @Share("copy") LocalRef<ItemStack> copy, @Local ItemStack stack) {
        EventHooks.onPlayerDestroyItem((Player) (Object) this, copy.get(), stack == this.getMainHandItem() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
    }

    @Inject(method = "attack", at = @At("TAIL"))
    private void kilt$resetStrengthTicker(Entity target, CallbackInfo ci) {
        this.resetAttackStrengthTicker();
    }

    @WrapOperation(method = "disableShield", at = @At(value = "FIELD", target = "Lnet/minecraft/world/item/Items;SHIELD:Lnet/minecraft/world/item/Item;"))
    private Item kilt$useUseItemItem(Operation<Item> original) {
        var item = original.call();

        if (item == Items.SHIELD) {
            return this.getUseItem().getItem();
        }

        return item;
    }

    @Inject(method = "stopSleepInBed", at = @At("HEAD"))
    private void kilt$callPlayerWakeup(boolean wakeImmediately, boolean updateLevelForSleepingPlayers, CallbackInfo ci) {
        EventHooks.onPlayerWakeup((Player) (Object) this, wakeImmediately, updateLevelForSleepingPlayers);
    }

    @ModifyExpressionValue(method = "causeFallDamage", at = @At(value = "FIELD", target = "Lnet/minecraft/world/entity/player/Abilities;mayfly:Z", opcode = Opcodes.GETFIELD))
    private boolean kilt$checkCanFly(boolean original) {
        return original || this.mayFly();
    }

    @Inject(method = "causeFallDamage", at = @At(value = "RETURN", ordinal = 0))
    private void kilt$onPlayerFallEvent(float fallDistance, float multiplier, DamageSource source, CallbackInfoReturnable<Boolean> cir) {
        EventHooks.onPlayerFall((Player) (Object) this, fallDistance, fallDistance);
    }

    @WrapOperation(method = "tryToStartFallFlying", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;is(Lnet/minecraft/world/item/Item;)Z"))
    private boolean kilt$checkCanElytraFly(ItemStack instance, Item item, Operation<Boolean> original) {
        if (KiltHelper.INSTANCE.hasMethodOverride(instance.getItem().getClass(), IItemExtension.class, "canElytraFly", ItemStack.class, LivingEntity.class)) {
            return instance.canElytraFly(this);
        }

        return original.call(instance, item);
    }

    // The item has just said that it flies. The game would ask it for durability on top of that.
    @WrapOperation(method = "tryToStartFallFlying", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ElytraItem;isFlyEnabled(Lnet/minecraft/world/item/ItemStack;)Z"))
    private boolean kilt$flyWithoutDurability(ItemStack stack, Operation<Boolean> original) {
        return KiltHelper.INSTANCE.hasMethodOverride(stack.getItem().getClass(), IItemExtension.class, "canElytraFly", ItemStack.class, LivingEntity.class) || original.call(stack);
    }

    @WrapOperation(method = "playStepSound", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;playMuffledStepSound(Lnet/minecraft/world/level/block/state/BlockState;)V"))
    private void kilt$playMuffledStepSoundAtPos(Player instance, BlockState state, Operation<Void> original, @Local(argsOnly = true) BlockPos pos) {
        if (kilt$hasOwnStepSound(state)) {
            ((EntityAccessor) instance).kilt$playMuffledStepSound(state, pos);
        } else {
            original.call(instance, state);
        }
    }

    @WrapOperation(method = "playStepSound", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;playCombinationStepSounds(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/state/BlockState;)V"))
    private void kilt$playCombinationStepSoundsAtPos(Player instance, BlockState primaryState, BlockState secondaryState, Operation<Void> original, @Local(argsOnly = true) BlockPos pos, @Local(ordinal = 1) BlockPos primaryPos) {
        if (kilt$hasOwnStepSound(primaryState) || kilt$hasOwnStepSound(secondaryState)) {
            ((EntityAccessor) instance).kilt$playCombinationStepSounds(primaryState, secondaryState, primaryPos, pos);
        } else {
            original.call(instance, primaryState, secondaryState);
        }
    }

    @Unique
    private static boolean kilt$hasOwnStepSound(BlockState state) {
        return KiltHelper.INSTANCE.hasMethodOverride(state.getBlock().getClass(), IBlockExtension.class, "getSoundType", BlockState.class, LevelReader.class, BlockPos.class, Entity.class);
    }

    @Inject(method = "giveExperiencePoints", at = @At("HEAD"), cancellable = true)
    private void kilt$checkXpChangeEvent(int xpPoints, CallbackInfo ci, @Local(argsOnly = true) LocalIntRef xpPointsRef) {
        PlayerXpEvent.XpChange event = NeoForge.EVENT_BUS.post(new PlayerXpEvent.XpChange((Player) (Object) this, xpPoints));

        if (event.isCanceled()) {
            ci.cancel();
            return;
        }

        xpPointsRef.set(event.getAmount());
    }

    // Here NeoForge calls giveExperienceLevels, which asks its mods.
    @WrapOperation(method = "onEnchantmentPerformed", at = @At(value = "FIELD", target = "Lnet/minecraft/world/entity/player/Player;experienceLevel:I", opcode = Opcodes.PUTFIELD, ordinal = 0))
    private void kilt$takeLevelsWithEvent(Player instance, int level, Operation<Void> original) {
        this.giveExperienceLevels(level - this.experienceLevel);
    }

    @Inject(method = "giveExperienceLevels", at = @At("HEAD"), cancellable = true)
    private void kilt$checkXpLevelChangeEvent(int xpLevels, CallbackInfo ci, @Local(argsOnly = true) LocalIntRef xplevelsRef) {
        PlayerXpEvent.LevelChange event = NeoForge.EVENT_BUS.post(new PlayerXpEvent.LevelChange((Player) (Object) this, xpLevels));

        if (event.isCanceled()) {
            ci.cancel();
            return;
        }

        xplevelsRef.set(event.getLevels());
    }

    @Unique private Component kilt$lastPlayerName = null;

    @WrapOperation(method = "getDisplayName", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/scores/PlayerTeam;formatNameForTeam(Lnet/minecraft/world/scores/Team;Lnet/minecraft/network/chat/Component;)Lnet/minecraft/network/chat/MutableComponent;"))
    private MutableComponent kilt$tryUseCustomDisplayName(Team playerTeam, Component playerName, Operation<MutableComponent> original) {
        if (this.displayname == null || !playerName.equals(kilt$lastPlayerName)) {
            this.kilt$lastPlayerName = playerName;
            this.displayname = EventHooks.getPlayerDisplayName((Player) (Object) this, playerName);
        }

        MutableComponent component = Component.empty();
        component = this.prefixes.stream().reduce(component, MutableComponent::append);
        component = component.append(original.call(playerTeam, this.displayname));
        component = this.suffixes.stream().reduce(component, MutableComponent::append);
        return component;
    }

    @WrapOperation(method = "getProjectile", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ProjectileWeaponItem;getSupportedHeldProjectiles()Ljava/util/function/Predicate;"))
    private Predicate<ItemStack> kilt$tryGetSupportedHeldProjectiles(ProjectileWeaponItem instance, Operation<Predicate<ItemStack>> original, @Local(argsOnly = true) ItemStack weaponStack) {
        if (KiltHelper.INSTANCE.hasMethodOverride(instance.getClass(), ProjectileWeaponItem.class, "getSupportedHeldProjectiles", ItemStack.class)) {
            return instance.getSupportedHeldProjectiles(weaponStack);
        }

        return original.call(instance);
    }

    @WrapOperation(method = "getProjectile", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ProjectileWeaponItem;getAllSupportedProjectiles()Ljava/util/function/Predicate;"))
    private Predicate<ItemStack> kilt$tryGetAllSupportedProjectiles(ProjectileWeaponItem instance, Operation<Predicate<ItemStack>> original, @Local(argsOnly = true) ItemStack weaponStack) {
        if (KiltHelper.INSTANCE.hasMethodOverride(instance.getClass(), ProjectileWeaponItem.class, "getAllSupportedProjectiles", ItemStack.class)) {
            return instance.getAllSupportedProjectiles(weaponStack);
        }

        return original.call(instance);
    }

    @Definition(id = "ItemStack", type = ItemStack.class)
    @Definition(id = "ARROW", field = "Lnet/minecraft/world/item/Items;ARROW:Lnet/minecraft/world/item/Item;")
    @Expression("new ItemStack(ARROW)")
    @ModifyExpressionValue(method = "getProjectile", at = @At("MIXINEXTRAS:EXPRESSION"))
    private ItemStack kilt$tryGetDefaultCreativeAmmo(ItemStack original, @Local(argsOnly = true) ItemStack weaponStack) {
        if (KiltHelper.INSTANCE.hasMethodOverride(weaponStack.getItem().getClass(), ProjectileWeaponItem.class, "getDefaultCreativeAmmo", Player.class, ItemStack.class)) {
            return ((ProjectileWeaponItem) weaponStack.getItem()).getDefaultCreativeAmmo((Player) (Object) this, weaponStack);
        }

        return original;
    }

    @ModifyReturnValue(method = "getProjectile", at = @At("RETURN"), slice = @Slice(from = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ProjectileWeaponItem;getSupportedHeldProjectiles()Ljava/util/function/Predicate;")))
    private ItemStack kilt$handleNeoGetProjectileHook(ItemStack original, @Local(argsOnly = true) ItemStack weaponStack) {
        return CommonHooks.getProjectile((Player) (Object) this, weaponStack, original);
    }

    @WrapOperation(method = "eat", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Inventory;add(Lnet/minecraft/world/item/ItemStack;)Z"))
    private boolean kilt$tryDropItemContainer(Inventory instance, ItemStack stack, Operation<Boolean> original) { // Kilt TODO: is this needed?
        var result = original.call(instance, stack);

        if (!result) {
            this.drop(stack, false);
        }

        return result;
    }

    @WrapOperation(method = "isScoping", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;is(Lnet/minecraft/world/item/Item;)Z"))
    private boolean kilt$checkHasSpyglassScopeAbility(ItemStack instance, Item item, Operation<Boolean> original) {
        return original.call(instance, item) || instance.canPerformAction(ItemAbilities.SPYGLASS_SCOPE);
    }

    @Override
    public Collection<MutableComponent> getPrefixes() {
        return this.prefixes;
    }

    @Override
    public Collection<MutableComponent> getSuffixes() {
        return this.suffixes;
    }

    @Unique private Component displayname = null;

    @Override
    public void refreshDisplayName() {
        Component playerName = this.getName();
        this.kilt$lastPlayerName = playerName;
        this.displayname = EventHooks.getPlayerDisplayName((Player) (Object) this, playerName);
    }

    @Override
    public @Nullable Pose getForcedPose() {
        return forcedPose;
    }

    @Override
    public void setForcedPose(Pose forcedPose) {
        this.forcedPose = forcedPose;
    }
}
