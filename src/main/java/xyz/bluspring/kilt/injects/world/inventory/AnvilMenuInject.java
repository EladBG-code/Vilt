// TRACKED HASH: 31fa78f22b9de5f08b03a4be3162c7c3334e121f
// Changed for Vilt, 28 December 2026.
package xyz.bluspring.kilt.injects.world.inventory;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.extensions.IItemExtension;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.bluspring.kilt.injections.world.inventory.AnvilMenuInjection;
import xyz.bluspring.kilt.util.KiltHelper;

@Mixin(AnvilMenu.class)
public abstract class AnvilMenuInject extends ItemCombinerMenu implements AnvilMenuInjection {
    @Shadow @Final private DataSlot cost;
    @Shadow private @Nullable String itemName;
    @Unique private static final ThreadLocal<Float> kilt$storedBreakChance = new ThreadLocal<>();

    public AnvilMenuInject(@Nullable MenuType<?> type, int containerId, Inventory playerInventory, ContainerLevelAccess access) {
        super(type, containerId, playerInventory, access);
    }

    @Inject(method = "onTake", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/Container;setItem(ILnet/minecraft/world/item/ItemStack;)V", ordinal = 0))
    private void kilt$getForgeBreakChance(Player player, ItemStack stack, CallbackInfo ci) {
        kilt$storedBreakChance.set(CommonHooks.onAnvilRepair(player, stack, this.inputSlots.getItem(0), this.inputSlots.getItem(1)));
    }

    @ModifyExpressionValue(method = "method_24922", at = @At(value = "CONSTANT", args = "floatValue=0.12"))
    private static float kilt$useForgeBreakChanceIfPossible(float original) {
        if (original == 0.12f) {
            var value = kilt$storedBreakChance.get();
            kilt$storedBreakChance.remove();

            return value;
        }

        return original;
    }

    // Neo: mods are asked before the game looks whether the left item can hold enchantments. Without a left item there is nothing to ask.
    @Inject(method = "createResult", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;isEmpty()Z", ordinal = 0), cancellable = true)
    private void kilt$checkForgeAnvilChange(CallbackInfo ci, @Local(ordinal = 0) ItemStack left) {
        if (!left.isEmpty() && !CommonHooks.onAnvilChange((AnvilMenu) (Object) this, left, this.inputSlots.getItem(1), this.resultSlots, this.itemName, 0, this.player))
            ci.cancel();
    }

    @WrapOperation(method = "createResult", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/enchantment/Enchantment;canEnchant(Lnet/minecraft/world/item/ItemStack;)Z"))
    private boolean kilt$askItemForEnchantment(Enchantment enchantment, ItemStack stack, Operation<Boolean> original, @Local Holder<Enchantment> holder) {
        if (KiltHelper.INSTANCE.hasMethodOverride(stack.getItem().getClass(), IItemExtension.class, "supportsEnchantment", ItemStack.class, Holder.class))
            return stack.supportsEnchantment(holder);

        return original.call(enchantment, stack);
    }

    @Inject(method = "createResult", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Mth;clamp(JJJ)J"))
    private void kilt$checkBook(CallbackInfo ci, @Local(ordinal = 1) LocalRef<ItemStack> result, @Local(ordinal = 2) ItemStack right) {
        if (right.has(DataComponents.STORED_ENCHANTMENTS) && !result.get().isBookEnchantable(right))
            result.set(ItemStack.EMPTY);
    }

    @Override
    public void setMaximumCost(long value) {
        this.cost.set((int) Mth.clamp(value, 0L, Integer.MAX_VALUE));
    }
}