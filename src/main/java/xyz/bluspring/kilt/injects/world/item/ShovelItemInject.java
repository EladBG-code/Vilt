// TRACKED HASH: 34022f33e65e37cd079c0272107db38813346ed5
// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.world.item;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import xyz.bluspring.kilt.helpers.mixin.CreateStatic;
import xyz.bluspring.kilt.injections.world.item.ShovelItemInjection;

import java.util.Map;

@Mixin(ShovelItem.class)
public abstract class ShovelItemInject extends DiggerItem implements ShovelItemInjection {
    public ShovelItemInject(Tier tier, TagKey<Block> blocks, Properties properties) {
        super(tier, blocks, properties);
    }

    @WrapOperation(method = "useOn", at = @At(value = "INVOKE", target = "Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;"))
    private <K, V> V kilt$tryUseCustomToolModifiedState(Map<K, V> flattenables, Object block, Operation<V> original, @Local(argsOnly = true) UseOnContext context, @Local BlockState state) {
        // Kilt: The block itself looks in the same map.
        return (V) state.getToolModifiedState(context, ItemAbilities.SHOVEL_FLATTEN, false);
    }

    @WrapOperation(method = "useOn", constant = @Constant(classValue = CampfireBlock.class))
    private boolean kilt$tryUseCustomToolModifiedStateForDouse(Object block, Operation<Boolean> original, @Local(argsOnly = true) UseOnContext context, @Local(ordinal = 0) BlockState state, @Share("doused") LocalRef<BlockState> doused) {
        doused.set(state.getToolModifiedState(context, ItemAbilities.SHOVEL_DOUSE, false));
        return doused.get() != null;
    }

    // Kilt: Any block can be doused, also one that has no "lit".
    @WrapOperation(method = "useOn", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;getValue(Lnet/minecraft/world/level/block/state/properties/Property;)Ljava/lang/Comparable;"))
    private <T extends Comparable<T>> T kilt$ignoreLitForDouse(BlockState state, Property<T> property, Operation<T> original, @Share("doused") LocalRef<BlockState> doused) {
        return doused.get() != null ? (T) Boolean.TRUE : original.call(state, property);
    }

    // Kilt: The block has already done this while it was asked.
    @WrapWithCondition(method = "useOn", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/CampfireBlock;dowse(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)V"))
    private boolean kilt$douseOnlyOnce(Entity entity, LevelAccessor level, BlockPos pos, BlockState state, @Share("doused") LocalRef<BlockState> doused) {
        return doused.get() == null;
    }

    @WrapOperation(method = "useOn", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;setValue(Lnet/minecraft/world/level/block/state/properties/Property;Ljava/lang/Comparable;)Ljava/lang/Object;"))
    private Object kilt$useDousedState(BlockState state, Property<?> property, Comparable<?> value, Operation<Object> original, @Share("doused") LocalRef<BlockState> doused) {
        return doused.get() != null ? doused.get() : original.call(state, property, value);
    }

    @CreateStatic
    private static BlockState getShovelPathingState(BlockState originalState) {
        return ShovelItemInjection.getShovelPathingState(originalState);
    }

    @Override
    public boolean canPerformAction(ItemStack stack, ItemAbility toolAction) {
        return ItemAbilities.DEFAULT_SHOVEL_ACTIONS.contains(toolAction);
    }
}
