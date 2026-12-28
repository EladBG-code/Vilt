// Changed for Vilt, 28 December 2026.
package xyz.bluspring.kilt.injects.world.item;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Cancellable;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.EventHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.bluspring.kilt.injections.world.item.BowItemInjection;

@Mixin(BowItem.class)
public abstract class BowItemInject implements BowItemInjection {
    @ModifyVariable(method = "releaseUsing", at = @At("STORE"), ordinal = 1)
    private int kilt$checkUseDurationEvent(int charge, ItemStack stack, Level level, LivingEntity livingEntity, @Local Player player, @Local(ordinal = 1) ItemStack projectile, @Cancellable CallbackInfo ci) {
        int newCharge = EventHooks.onArrowLoose(stack, level, player, charge, !projectile.isEmpty());

        if (newCharge < 0)
            ci.cancel();

        return newCharge;
    }

    @ModifyExpressionValue(method = "use", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;isEmpty()Z"))
    private boolean kilt$callArrowNockEvent(boolean flag, Level level, Player player, InteractionHand usedHand, @Local ItemStack bow, @Cancellable CallbackInfoReturnable<InteractionResultHolder<ItemStack>> cir) {
        var result = EventHooks.onArrowNock(bow, level, player, usedHand, flag);

        if (result != null)
            cir.setReturnValue(result);

        return flag;
    }
}
