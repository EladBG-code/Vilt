// Changed for Vilt, 28 December 2026.
package xyz.bluspring.kilt.injects.world.inventory;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import com.llamalad7.mixinextras.sugar.ref.LocalFloatRef;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.extensions.IItemExtension;
import net.neoforged.neoforge.event.EventHooks;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.bluspring.kilt.util.KiltHelper;

@Mixin(EnchantmentMenu.class)
public abstract class EnchantmentMenuInject {
    @Shadow @Final public int[] costs;
    @Shadow @Final private Container enchantSlots;

    /*@Mixin(targets = "net.minecraft.world.inventory.EnchantmentMenu$2")
    public abstract static class AnonymousEnchantFuelSlotInject {
        @ModifyReturnValue(method = "mayPlace", at = @At("RETURN"))
        private boolean kilt$checkIsValidEnchantingFuel(boolean original, @Local(argsOnly = true) ItemStack stack) {
            return original || stack.is(Tags.Items.ENCHANTING_FUELS);
        }
    }*/

    @ModifyExpressionValue(method = "method_17411", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/EnchantingTableBlock;isValidBookShelf(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;)Z"))
    private boolean kilt$addEnchantPowerBonus(boolean original, ItemStack itemStack, Level level, BlockPos blockPos, @Share("enchantPowerBonus") LocalFloatRef enchantPowerBonusRef, @Local(ordinal = 1) BlockPos pos2) {
        if (original) {
            enchantPowerBonusRef.set(enchantPowerBonusRef.get() + level.getBlockState(blockPos.offset(pos2)).getEnchantPowerBonus(level, blockPos.offset(pos2)));
        }

        return original;
    }

    @ModifyArg(method = "method_17411", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;getEnchantmentCost(Lnet/minecraft/util/RandomSource;IILnet/minecraft/world/item/ItemStack;)I"), index = 1)
    private int kilt$useForgeEnchantBonus(int enchantBonus, @Share("enchantPowerBonus") LocalFloatRef enchantPowerBonusRef) {
        return (int) enchantPowerBonusRef.get();
    }

    @Definition(id = "costs", field = "Lnet/minecraft/world/inventory/EnchantmentMenu;costs:[I")
    @Expression("this.costs[?] < ? + 1")
    @ModifyExpressionValue(method = "method_17411", at = @At("MIXINEXTRAS:EXPRESSION"))
    private boolean kilt$callForgeSetEnchantmentLevelEvent(boolean original, @Local(ordinal = 1) int k, @Local(argsOnly = true) Level level, @Local(argsOnly = true) BlockPos pos, @Share("enchantPowerBonus") LocalFloatRef enchantPowerBonusRef, @Local(ordinal = 0) ItemStack stack) {
        if (original) {
            this.costs[k] = EventHooks.onEnchantmentLevelSet(level, pos, k, (int) enchantPowerBonusRef.get(), stack, 0);
            return false;
        } else {
            this.costs[k] = EventHooks.onEnchantmentLevelSet(level, pos, k, (int) enchantPowerBonusRef.get(), stack, this.costs[k]);
        }

        return original;
    }

    // Neo: the item says what becomes of it, as a book turns into an enchanted book.
    @WrapOperation(method = "method_17410", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;is(Lnet/minecraft/world/item/Item;)Z"))
    private boolean kilt$letItemEnchantItself(ItemStack stack, Item book, Operation<Boolean> original, @Local List<EnchantmentInstance> enchantments, @Local(ordinal = 2) LocalRef<ItemStack> result, @Share("isEnchanted") LocalBooleanRef isEnchanted) {
        if (!KiltHelper.INSTANCE.hasMethodOverride(stack.getItem().getClass(), IItemExtension.class, "applyEnchantments", ItemStack.class, List.class))
            return original.call(stack, book);

        result.set(stack.getItem().applyEnchantments(stack, enchantments));
        this.enchantSlots.setItem(0, result.get());
        isEnchanted.set(true);
        return false;
    }

    @WrapOperation(method = "method_17410", at = @At(value = "INVOKE", target = "Ljava/util/List;iterator()Ljava/util/Iterator;"))
    private Iterator<EnchantmentInstance> kilt$enchantOnce(List<EnchantmentInstance> enchantments, Operation<Iterator<EnchantmentInstance>> original, @Local(index = 8) ItemStack stack, @Share("isEnchanted") LocalBooleanRef isEnchanted, @Share("result") LocalRef<ItemStack> result, @Share("enchantments") LocalRef<List<EnchantmentInstance>> enchantmentsRef) {
        result.set(stack);
        enchantmentsRef.set(enchantments);
        return isEnchanted.get() ? Collections.emptyIterator() : original.call(enchantments);
    }

    // The game's local variables can't be read here any more, after the loop.
    @Inject(method = "method_17410", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;consume(ILnet/minecraft/world/entity/LivingEntity;)V"))
    private void kilt$tellOfEnchantedItem(CallbackInfo ci, @Local(argsOnly = true) Player player, @Share("result") LocalRef<ItemStack> result, @Share("enchantments") LocalRef<List<EnchantmentInstance>> enchantments) {
        CommonHooks.onPlayerEnchantItem(player, result.get(), enchantments.get());
    }

    /*@WrapOperation(method = "quickMoveStack", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;is(Lnet/minecraft/world/item/Item;)Z", ordinal = 0))
    private boolean kilt$checkIsEnchantingFuel(ItemStack instance, Item item, Operation<Boolean> original) {
        return original.call(instance, item) || instance.is(Tags.Items.ENCHANTING_FUELS);
    }*/
}
