// TRACKED HASH: debf6874a4415fcbb527c106a281c5bd27a0b454
// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.world.item;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;

import com.bawnorton.mixinsquared.TargetHandler;
import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReceiver;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.neoforged.neoforge.client.event.AddAttributeTooltipsEvent;
import net.neoforged.neoforge.client.event.GatherSkippedAttributeTooltipsEvent;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.ItemAbility;
import net.neoforged.neoforge.common.MutableDataComponentHolder;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.extensions.IItemStackExtension;
import net.neoforged.neoforge.common.util.AttributeTooltipContext;
import net.neoforged.neoforge.common.util.AttributeUtil;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.bluspring.kilt.helpers.mixin.Forwarder;
import xyz.bluspring.kilt.helpers.mixin.GameMethod;
import xyz.bluspring.kilt.injections.world.item.ItemStackInjection;
import xyz.bluspring.kilt.util.KiltHelper;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.component.PatchedDataComponentMap;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.ItemLike;

@Mixin(ItemStack.class)
public abstract class ItemStackInject implements MutableDataComponentHolder, IItemStackExtension, ItemStackInjection {

    @Shadow public abstract Item getItem();
    @Shadow public abstract InteractionResult useOn(UseOnContext context);
    @Shadow public abstract boolean isEmpty();
    @Shadow @Final private PatchedDataComponentMap components;

    @Shadow
    public abstract ItemEnchantments getEnchantments();

    @Shadow
    public abstract boolean is(Item item);

    @Shadow
    public abstract Rarity getRarity();

    @Shadow
    public abstract void hurtAndBreak(int damage, ServerLevel level, @Nullable ServerPlayer player, Consumer<Item> onBreak);

    public ItemStackInject(ItemLike item, int count) {}

    @Override
    public boolean isComponentsPatchEmpty() {
        return !this.isEmpty() ? this.components.isPatchEmpty() : true;
    }

    @ModifyReturnValue(method = "is(Lnet/minecraft/core/Holder;)Z", at = @At("RETURN"))
    private boolean kilt$checkMatchesDeferredHolder(boolean original, @Local(argsOnly = true) Holder<Item> holder) {
        return original || this.is(holder.value());
    }

    @Unique
    private Function<UseOnContext, InteractionResult> kilt$callback;

    @Inject(method = "useOn", at = @At("HEAD"), cancellable = true)
    private void kilt$tryPlaceItemInWorld(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
        if (this.kilt$callback == null) {
            var e = NeoForge.EVENT_BUS.post(new UseItemOnBlockEvent(context, UseItemOnBlockEvent.UsePhase.ITEM_AFTER_BLOCK));
            if (e.isCanceled()) {
                cir.setReturnValue(e.getCancellationResult().result());
            } else if (!context.getLevel().isClientSide()) {
                cir.setReturnValue(CommonHooks.onPlaceItemIntoWorld(context));
            }
        }
    }

    @Override
    public InteractionResult onItemUseFirst(UseOnContext context) {
        var e = NeoForge.EVENT_BUS.post(new UseItemOnBlockEvent(context, UseItemOnBlockEvent.UsePhase.ITEM_BEFORE_BLOCK));
        if (e.isCanceled()) return e.getCancellationResult().result();
        return this.onItemUse(context, c -> this.getItem().onItemUseFirst((ItemStack) (Object) this, context));
    }

    // Kilt: Minecraft's useOn is what NeoForge has in here, so everything that mods change in it counts for this too.
    private InteractionResult onItemUse(UseOnContext context, Function<UseOnContext, InteractionResult> callback) {
        var previous = this.kilt$callback;
        this.kilt$callback = callback;

        try {
            return this.useOn(context);
        } finally {
            this.kilt$callback = previous;
        }
    }

    @WrapOperation(method = "useOn", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/Item;useOn(Lnet/minecraft/world/item/context/UseOnContext;)Lnet/minecraft/world/InteractionResult;"))
    private InteractionResult kilt$tryUseOnCallback(Item instance, UseOnContext context, Operation<InteractionResult> original) {
        var callback = this.kilt$callback;
        if (callback == null)
            return original.call(instance, context);

        // Kilt: If the item uses its stack by itself, that is a use of its own.
        this.kilt$callback = null;
        return callback.apply(context);
    }

    // Kilt: Ignore wrapEncodingExceptions

    @WrapOperation(method = "getMaxStackSize", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getOrDefault(Lnet/minecraft/core/component/DataComponentType;Ljava/lang/Object;)Ljava/lang/Object;"))
    private Object tryUseForgeMaxStackSize(ItemStack instance, DataComponentType<Integer> type, Object fallback, Operation<Object> original) {
        if (KiltHelper.INSTANCE.hasMethodOverride(instance.getItem().getClass(), Item.class, "getMaxStackSize", ItemStack.class)) {
            return instance.getItem().getMaxStackSize((ItemStack) (Object) this);
        }

        return original.call(instance, type, fallback);
    }

    @Definition(id = "getDamageValue", method = "Lnet/minecraft/world/item/ItemStack;getDamageValue()I")
    @Expression("this.getDamageValue() > 0")
    @ModifyExpressionValue(method = "isDamaged", at = @At("MIXINEXTRAS:EXPRESSION"))
    private boolean tryUseIsDamaged(boolean original) {
        if (KiltHelper.INSTANCE.hasMethodOverride(getItem().getClass(), Item.class, "isDamaged", ItemStack.class)) {
            return getItem().isDamaged((ItemStack) (Object) this);
        }
        return original;
    }

    @ModifyReturnValue(method = "getDamageValue", at = @At("RETURN"))
    private int tryUseItemGetDamage(int original) {
        if (KiltHelper.INSTANCE.hasMethodOverride(getItem().getClass(), Item.class, "getDamage", ItemStack.class)) {
            return getItem().getDamage((ItemStack) (Object) this);
        }
        return original;
    }

    @WrapOperation(method = "setDamageValue", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;set(Lnet/minecraft/core/component/DataComponentType;Ljava/lang/Object;)Ljava/lang/Object;"))
    private <T> Object trySetItemDamage(ItemStack instance, DataComponentType<? super T> component, T value, Operation<Object> original) {
        if (KiltHelper.INSTANCE.hasMethodOverride(getItem().getClass(), Item.class, "setDamage", ItemStack.class, int.class)) {
            getItem().setDamage((ItemStack) (Object) this, (Integer) value);
            return null;
        }

        return original.call(instance, component, value);
    }

    @ModifyReturnValue(method = "getMaxDamage", at = @At("RETURN"))
    private int tryItemGetMaxDamage(int original) {
        if (KiltHelper.INSTANCE.hasMethodOverride(getItem().getClass(), Item.class, "getMaxDamage", ItemStack.class)) {
            return getItem().getMaxDamage((ItemStack) (Object) this);
        }
        return original;
    }

    @Unique private LivingEntity kilt$currentEntity = null;

    @Override
    public void hurtAndBreak(int damage, ServerLevel level, @Nullable LivingEntity entity, Consumer<Item> onBreak) {
        try {
            this.kilt$currentEntity = entity;
            this.hurtAndBreak(damage, level, kilt$asPlayer(entity), onBreak);
        } finally {
            this.kilt$currentEntity = null;
        }
    }

    @Forwarder
    private void kilt$forwardHurtAndBreak(int damage, ServerLevel level, @Nullable ServerPlayer player, Consumer<Item> onBreak) {
        this.hurtAndBreak(damage, level, this.kilt$getOwner(player), onBreak);
    }

    @Unique
    private static @Nullable ServerPlayer kilt$asPlayer(@Nullable LivingEntity entity) {
        return entity instanceof ServerPlayer player ? player : null;
    }

    @Unique
    private @Nullable LivingEntity kilt$getOwner(@Nullable ServerPlayer player) {
        return player == null ? this.kilt$currentEntity : player;
    }

    @Definition(id = "player", local = @Local(type = ServerPlayer.class, argsOnly = true))
    @Expression("player == null")
    @ModifyVariable(method = "hurtAndBreak(ILnet/minecraft/server/level/ServerLevel;Lnet/minecraft/server/level/ServerPlayer;Ljava/util/function/Consumer;)V", at = @At(value = "MIXINEXTRAS:EXPRESSION", ordinal = 0), argsOnly = true)
    private int kilt$tryHandleDamageItem(int damage, @Local(argsOnly = true) Consumer<Item> onBroken, @Local(argsOnly = true) ServerPlayer player) {
        return this.getItem().damageItem((ItemStack) (Object) this, damage, this.kilt$getOwner(player), onBroken);
    }

    @WrapOperation(method = "hurtAndBreak(ILnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;hurtAndBreak(ILnet/minecraft/server/level/ServerLevel;Lnet/minecraft/server/level/ServerPlayer;Ljava/util/function/Consumer;)V"))
    private void kilt$tryUseNeoHurtAndBreak(ItemStack instance, int damage, ServerLevel level, ServerPlayer player, Consumer<Item> onBreak, Operation<Void> original, @Local(argsOnly = true) LivingEntity entity) {
        try {
            if (player == null && entity != null)
                this.kilt$currentEntity = entity;

            original.call(instance, damage, level, player, onBreak);
        } finally {
            this.kilt$currentEntity = null;
        }
    }

    @Definition(id = "withStyle", method = "Lnet/minecraft/network/chat/MutableComponent;withStyle(Lnet/minecraft/ChatFormatting;)Lnet/minecraft/network/chat/MutableComponent;")
    @Definition(id = "getRarity", method = "Lnet/minecraft/world/item/ItemStack;getRarity()Lnet/minecraft/world/item/Rarity;")
    @Definition(id = "color", method = "Lnet/minecraft/world/item/Rarity;color()Lnet/minecraft/ChatFormatting;")
    @Expression("?.withStyle(this.getRarity().color())")
    @WrapOperation(
        method = {"getTooltipLines", "getDisplayName"},
        at = @At(value = "MIXINEXTRAS:EXPRESSION"),
        expect = 2
    )
    private MutableComponent kilt$applyRarityStyleModifier(
        MutableComponent instance, ChatFormatting chatFormatting, Operation<MutableComponent> original
    ) {
        var rarity = this.getRarity();
        if (rarity.kilt$hasCustomStyleModifier()) {
            return instance.withStyle(rarity.getStyleModifier());
        }
        return original.call(instance, chatFormatting);
    }

    @ModifyReturnValue(method = "getTooltipLines", at = @At(value = "RETURN", ordinal = 1))
    private List<Component> onItemTooltip(List<Component> original, Item.TooltipContext tooltipContext, @Nullable Player player, TooltipFlag tooltipFlag) {
        EventHooks.onItemTooltip((ItemStack) (Object) this, player, original, tooltipFlag, tooltipContext);
        return original;
    }

    @Shadow
    protected abstract void addAttributeTooltips(Consumer<Component> tooltipAdder, @Nullable Player player);

    @Shadow
    protected abstract void addModifierTooltip(Consumer<Component> tooltipAdder, @Nullable Player player, Holder<Attribute> attribute, AttributeModifier modifier);

    @Unique private static final ThreadLocal<GatherSkippedAttributeTooltipsEvent> kilt$skippedAttributes = new ThreadLocal<>();

    // Neo: mods can leave out or add lines, and the attributes of mods say themselves how they are written.
    @WrapOperation(method = "getTooltipLines", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;addAttributeTooltips(Ljava/util/function/Consumer;Lnet/minecraft/world/entity/player/Player;)V"))
    private void kilt$askModsForAttributeTooltips(ItemStack stack, Consumer<Component> tooltipAdder, @Nullable Player player, Operation<Void> original, @Local(argsOnly = true) Item.TooltipContext context, @Local(argsOnly = true) TooltipFlag flag) {
        AttributeTooltipContext attributeContext = AttributeTooltipContext.of(player, context, flag);

        // What Fabric mods do to the game's lines would be lost in NeoForge's.
        if (GameMethod.isChangedByFabricMod(this::addAttributeTooltips) || GameMethod.isChangedByFabricMod(() -> this.addModifierTooltip(null, null, null, null))) {
            GatherSkippedAttributeTooltipsEvent skipped = new GatherSkippedAttributeTooltipsEvent(stack, attributeContext);
            if (stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY).showInTooltip())
                NeoForge.EVENT_BUS.post(skipped);

            if (!skipped.isSkippingAll()) {
                kilt$skippedAttributes.set(skipped);
                try {
                    original.call(stack, tooltipAdder, player);
                } finally {
                    kilt$skippedAttributes.remove();
                }
            }

            NeoForge.EVENT_BUS.post(new AddAttributeTooltipsEvent(stack, tooltipAdder, attributeContext));
        } else {
            AttributeUtil.addAttributeTooltips(stack, tooltipAdder, attributeContext);
        }
    }

    @WrapOperation(method = "addAttributeTooltips", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;forEachModifier(Lnet/minecraft/world/entity/EquipmentSlotGroup;Ljava/util/function/BiConsumer;)V"))
    private void kilt$leaveOutSkippedAttributes(ItemStack stack, EquipmentSlotGroup group, BiConsumer<Holder<Attribute>, AttributeModifier> adder, Operation<Void> original) {
        GatherSkippedAttributeTooltipsEvent skipped = kilt$skippedAttributes.get();

        if (skipped == null)
            original.call(stack, group, adder);
        else if (!skipped.isSkipped(group))
            original.call(stack, group, (BiConsumer<Holder<Attribute>, AttributeModifier>) (attribute, modifier) -> {
                if (!skipped.isSkipped(modifier.id()))
                    adder.accept(attribute, modifier);
            });
    }

    // Kilt: okay seriously what's the point of this?
    @Override
    public ItemEnchantments getTagEnchantments() {
        return this.getEnchantments();
    }

    @ModifyReceiver(method = "forEachModifier(Lnet/minecraft/world/entity/EquipmentSlotGroup;Ljava/util/function/BiConsumer;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/component/ItemAttributeModifiers;forEach(Lnet/minecraft/world/entity/EquipmentSlotGroup;Ljava/util/function/BiConsumer;)V", ordinal = 0))
    private ItemAttributeModifiers computeModifiedAttributesGroup(ItemAttributeModifiers instance, EquipmentSlotGroup slotGroup, BiConsumer<Holder<Attribute>, AttributeModifier> action) {
        return CommonHooks.computeModifiedAttributes((ItemStack) (Object) this, instance);
    }

    @WrapOperation(method = "forEachModifier(Lnet/minecraft/world/entity/EquipmentSlotGroup;Ljava/util/function/BiConsumer;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/Item;getDefaultAttributeModifiers()Lnet/minecraft/world/item/component/ItemAttributeModifiers;"))
    private ItemAttributeModifiers getDefaultModifiersAndComputeModifiedAttributesGroup(Item instance, Operation<ItemAttributeModifiers> original) {
        if (KiltHelper.INSTANCE.hasMethodOverride(instance.getClass(), Item.class, "getDefaultAttributeModifiers", ItemStack.class)) {
            return CommonHooks.computeModifiedAttributes((ItemStack) (Object) this, getItem().getDefaultAttributeModifiers((ItemStack) (Object) this));
        }
        return CommonHooks.computeModifiedAttributes((ItemStack) (Object) this, original.call(instance));
    }

    @ModifyReceiver(method = "forEachModifier(Lnet/minecraft/world/entity/EquipmentSlot;Ljava/util/function/BiConsumer;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/component/ItemAttributeModifiers;forEach(Lnet/minecraft/world/entity/EquipmentSlot;Ljava/util/function/BiConsumer;)V", ordinal = 0))
    private ItemAttributeModifiers computeModifiedAttributes(ItemAttributeModifiers instance, EquipmentSlot equipmentSlot, BiConsumer<Holder<Attribute>, AttributeModifier> action) {
        return CommonHooks.computeModifiedAttributes((ItemStack) (Object) this, instance);
    }

    @WrapOperation(method = "forEachModifier(Lnet/minecraft/world/entity/EquipmentSlot;Ljava/util/function/BiConsumer;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/Item;getDefaultAttributeModifiers()Lnet/minecraft/world/item/component/ItemAttributeModifiers;"))
    private ItemAttributeModifiers getDefaultModifiersAndComputeModifiedAttributes(Item instance, Operation<ItemAttributeModifiers> original) {
        if (KiltHelper.INSTANCE.hasMethodOverride(instance.getClass(), Item.class, "getDefaultAttributeModifiers", ItemStack.class)) {
            return CommonHooks.computeModifiedAttributes((ItemStack) (Object) this, getItem().getDefaultAttributeModifiers((ItemStack) (Object) this));
        }
        return CommonHooks.computeModifiedAttributes((ItemStack) (Object) this, original.call(instance));
    }

    @TargetHandler(mixin = "io.github.fabricators_of_create.porting_lib.tool.mixin.ItemStackMixin", name = "canPerformAction")
    @Inject(method = "@MixinSquared:Handler", at = @At("HEAD"), cancellable = true, order = 1050)
    private void kilt$checkCanPerformActionForge(io.github.fabricators_of_create.porting_lib.tool.ItemAbility toolAction, CallbackInfoReturnable<Boolean> cir) {
        var forgeToolAction = ItemAbility.kilt$getNullable(toolAction.name());
        if (forgeToolAction != null && this.canPerformAction(forgeToolAction)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "canBeHurtBy", at = @At("HEAD"), cancellable = true)
    private void kilt$checkCanBeHurtBy(DamageSource damageSource, CallbackInfoReturnable<Boolean> cir) {
        if (!this.getItem().canBeHurtBy((ItemStack) (Object) this, damageSource))
            cir.setReturnValue(false);
    }
}
