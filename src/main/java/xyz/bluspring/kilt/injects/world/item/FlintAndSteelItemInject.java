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
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.bluspring.kilt.helpers.FireLighting;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.FlintAndSteelItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

@Mixin(FlintAndSteelItem.class)
public abstract class FlintAndSteelItemInject extends Item {
    public FlintAndSteelItemInject(Properties properties) {
        super(properties);
    }

    @Definition(id = "blockState", local = @Local(type = BlockState.class))
    @Definition(id = "level", local = @Local(type = Level.class))
    @Definition(id = "getBlockState", method = "Lnet/minecraft/world/level/Level;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;")
    @Definition(id = "blockPos", local = @Local(type = BlockPos.class))
    @Expression("blockState = level.getBlockState(blockPos)")
    @Inject(method = "useOn", at = @At(value = "MIXINEXTRAS:EXPRESSION", shift = At.Shift.AFTER))
    private void kilt$getToolModifiedState(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir, @Local BlockState state, @Share("blockstate2") LocalRef<BlockState> stateRef) {
        stateRef.set(state.getToolModifiedState(context, ItemAbilities.FIRESTARTER_LIGHT, false));
    }

    @ModifyExpressionValue(method = "useOn", at = {
        @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/CampfireBlock;canLight(Lnet/minecraft/world/level/block/state/BlockState;)Z"),
        @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/CandleBlock;canLight(Lnet/minecraft/world/level/block/state/BlockState;)Z"),
        @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/CandleCakeBlock;canLight(Lnet/minecraft/world/level/block/state/BlockState;)Z")
    })
    private boolean kilt$checkHasToolModified(boolean original, @Local BlockState state, @Share("blockstate2") LocalRef<BlockState> stateRef) {
        return FireLighting.canLight(original, state, stateRef.get());
    }

    @WrapOperation(method = "useOn", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;setValue(Lnet/minecraft/world/level/block/state/properties/Property;Ljava/lang/Comparable;)Ljava/lang/Object;"))
    private Object kilt$tryUseCustomState(BlockState instance, Property<?> property, Comparable<?> value, Operation<Object> original, @Share("blockstate2") LocalRef<BlockState> stateRef) {
        // Kilt: The block of a mod may turn into another block, one that has no "lit" to set.
        if (FireLighting.isOfMod(instance, stateRef.get())) {
            return stateRef.get();
        }

        return original.call(instance, property, value);
    }

    @Override
    public boolean canPerformAction(ItemStack stack, ItemAbility itemAbility) {
        return ItemAbilities.DEFAULT_FLINT_ACTIONS.contains(itemAbility);
    }
}
