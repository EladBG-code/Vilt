// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.world.item;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;
import net.neoforged.neoforge.common.extensions.IBlockExtension;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.bluspring.kilt.util.KiltHelper;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.FireChargeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

@Mixin(FireChargeItem.class)
public abstract class FireChargeItemInject extends Item {
    public FireChargeItemInject(Properties properties) {
        super(properties);
    }

    @Definition(id = "bl", local = @Local(type = boolean.class))
    @Expression("bl = false")
    @Inject(method = "useOn", at = @At(value = "MIXINEXTRAS:EXPRESSION", shift = At.Shift.AFTER))
    private void kilt$getToolModifiedState(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir, @Local BlockState state, @Share("blockstate2") LocalRef<BlockState> stateRef) {
        stateRef.set(state.getToolModifiedState(context, ItemAbilities.FIRESTARTER_LIGHT, false));
    }

    @Definition(id = "canLight", method = "Lnet/minecraft/world/level/block/CandleCakeBlock;canLight(Lnet/minecraft/world/level/block/state/BlockState;)Z")
    @Definition(id = "blockState", local = @Local(type = BlockState.class))
    @Expression("canLight(blockState) == 0")
    @ModifyExpressionValue(method = "useOn", at = @At("MIXINEXTRAS:EXPRESSION"))
    private boolean kilt$checkHasToolModified(boolean original, @Share("blockstate2") LocalRef<BlockState> stateRef) {
        return original && stateRef.get() == null;
    }

    @WrapOperation(method = "useOn", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;setValue(Lnet/minecraft/world/level/block/state/properties/Property;Ljava/lang/Comparable;)Ljava/lang/Object;"))
    private Object kilt$tryUseCustomState(BlockState instance, Property<?> property, Comparable<?> value, Operation<Object> original, @Share("blockstate2") LocalRef<BlockState> stateRef) {
        // Kilt: The block of a mod may turn into another block, one that has no "lit" to set.
        if (kilt$lightsInItsOwnWay(instance) && stateRef.get() != null) {
            return stateRef.get();
        }

        return original.call(instance, property, value);
    }

    @Unique
    private static boolean kilt$lightsInItsOwnWay(BlockState state) {
        return KiltHelper.INSTANCE.hasMethodOverride(state.getBlock().getClass(), IBlockExtension.class, "getToolModifiedState", BlockState.class, UseOnContext.class, ItemAbility.class, boolean.class);
    }

    @Override
    public boolean canPerformAction(ItemStack stack, ItemAbility itemAbility) {
        return ItemAbilities.DEFAULT_FIRECHARGE_ACTIONS.contains(itemAbility);
    }
}
