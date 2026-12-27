// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.core.dispenser;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DispenseItemBehavior;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DispensibleContainerItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.TntBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.extensions.IDispensibleContainerItemExtension;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.bluspring.kilt.helpers.FireLighting;
import xyz.bluspring.kilt.util.KiltHelper;

@Mixin(DispenseItemBehavior.class)
public interface DispenseItemBehaviorInject {
    @Mixin(targets = "net/minecraft/core/dispenser/DispenseItemBehavior$6")
    public abstract static class BucketDispenseItemBehaviorInject {
        @WrapOperation(method = "execute", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/DispensibleContainerItem;emptyContents(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/BlockHitResult;)Z"))
        private boolean kilt$tryForgeEmptyContents(DispensibleContainerItem instance, Player player, Level level, BlockPos blockPos, BlockHitResult hitResult, Operation<Boolean> original, @Local(argsOnly = true) ItemStack stack) {
            if (KiltHelper.INSTANCE.hasMethodOverride(instance.getClass(), IDispensibleContainerItemExtension.class, "emptyContents", Player.class, Level.class, BlockPos.class, BlockHitResult.class, ItemStack.class)) {
                return instance.emptyContents(player, level, blockPos, hitResult, stack);
            }

            return original.call(instance, player, level, blockPos, hitResult);
        }
    }

    @Mixin(targets = "net/minecraft/core/dispenser/DispenseItemBehavior$8")
    public abstract static class FlintAndSteelDispenseItemBehaviorInject {
        @Inject(method = "execute", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/CampfireBlock;canLight(Lnet/minecraft/world/level/block/state/BlockState;)Z"))
        private void kilt$getToolModifiedState(BlockSource source, ItemStack stack, CallbackInfoReturnable<ItemStack> cir, @Local ServerLevel level, @Local Direction direction, @Local BlockPos pos, @Local BlockState state, @Share("blockstate2") LocalRef<BlockState> stateRef) {
            var hitResult = new BlockHitResult(pos.getCenter(), direction.getOpposite(), pos, false);
            stateRef.set(state.getToolModifiedState(new UseOnContext(level, null, InteractionHand.MAIN_HAND, stack, hitResult), ItemAbilities.FIRESTARTER_LIGHT, false));
        }

        @ModifyExpressionValue(method = "execute", at = {
            @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/CampfireBlock;canLight(Lnet/minecraft/world/level/block/state/BlockState;)Z"),
            @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/CandleBlock;canLight(Lnet/minecraft/world/level/block/state/BlockState;)Z"),
            @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/CandleCakeBlock;canLight(Lnet/minecraft/world/level/block/state/BlockState;)Z")
        })
        private boolean kilt$checkHasToolModified(boolean original, @Local BlockState state, @Share("blockstate2") LocalRef<BlockState> stateRef) {
            return FireLighting.canLight(original, state, stateRef.get());
        }

        @WrapOperation(method = "execute", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;setValue(Lnet/minecraft/world/level/block/state/properties/Property;Ljava/lang/Comparable;)Ljava/lang/Object;"))
        private Object kilt$tryUseCustomState(BlockState instance, Property<?> property, Comparable<?> value, Operation<Object> original, @Share("blockstate2") LocalRef<BlockState> stateRef) {
            // Kilt: The block of a mod may turn into another block, one that has no "lit" to set.
            if (FireLighting.isOfMod(instance, stateRef.get())) {
                return stateRef.get();
            }

            return original.call(instance, property, value);
        }

        @Definition(id = "blockState", local = @Local(type = BlockState.class))
        @Definition(id = "getBlock", method = "Lnet/minecraft/world/level/block/state/BlockState;getBlock()Lnet/minecraft/world/level/block/Block;")
        @Definition(id = "TntBlock", type = TntBlock.class)
        @Expression("blockState.getBlock() instanceof TntBlock")
        @ModifyExpressionValue(method = "execute", at = @At("MIXINEXTRAS:EXPRESSION"))
        private boolean kilt$checkIsFlammable(boolean original, @Local BlockState state, @Local ServerLevel level, @Local BlockPos pos, @Local(argsOnly = true) BlockSource source) {
            if (!original) {
                if (state.isFlammable(level, pos, source.state().getValue(DispenserBlock.FACING).getOpposite())) {
                    return true;
                }
            }

            return original;
        }

        @WrapOperation(method = "execute", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/TntBlock;explode(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)V"))
        private void kilt$checkTNTBlockState(Level level, BlockPos pos, Operation<Void> original, @Local BlockState state, @Local(argsOnly = true) BlockSource source) {
            if (state.getBlock() instanceof TntBlock tnt && !KiltHelper.INSTANCE.hasMethodOverride(tnt.getClass(), TntBlock.class, "onCaughtFire", BlockState.class, Level.class, BlockPos.class, Direction.class, LivingEntity.class))
                original.call(level, pos);
            else
                state.onCaughtFire(level, pos, source.state().getValue(DispenserBlock.FACING).getOpposite(), null);
        }

        @WrapWithCondition(method = "execute", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;removeBlock(Lnet/minecraft/core/BlockPos;Z)Z"))
        private boolean kilt$checkIsTNTBlock(ServerLevel instance, BlockPos pos, boolean isMoving, @Local BlockState state) {
            return state.getBlock() instanceof TntBlock;
        }
    }
}
