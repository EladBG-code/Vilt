// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.world.item;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.datafixers.util.Pair;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;
import net.neoforged.neoforge.event.EventHooks;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;

@Mixin(HoeItem.class)
public abstract class HoeItemInject extends DiggerItem {
    public HoeItemInject(Tier tier, TagKey<Block> blocks, Properties properties) {
        super(tier, blocks, properties);
    }

    @Shadow public static Consumer<UseOnContext> changeIntoState(BlockState state) {
        throw new IllegalStateException();
    }

    @Shadow
    @Final
    protected static Map<Block, Pair<Predicate<UseOnContext>, Consumer<UseOnContext>>> TILLABLES;

    // Kilt: NeoForge has no use for the map. What is different in it later was put there by Fabric mods.
    @Unique
    private static Map<Block, Pair<Predicate<UseOnContext>, Consumer<UseOnContext>>> kilt$vanillaTillables;

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void kilt$rememberVanillaTillables(CallbackInfo ci) {
        kilt$vanillaTillables = Map.copyOf(TILLABLES);
    }

    @WrapOperation(method = "useOn", at = @At(value = "INVOKE", target = "Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;", ordinal = 0))
    private <K, V> V kilt$tryGetForgeTillable(Map<K, V> instance, Object block, Operation<V> original, @Local Level level, @Local BlockPos pos, @Local(argsOnly = true) UseOnContext context) {
        var state = level.getBlockState(pos);
        var modifiedState = EventHooks.onToolUse(state, context, ItemAbilities.HOE_TILL, false);

        // Kilt: Nobody changed or refused it in the event, so the block decides, as in BlockState.getToolModifiedState.
        if (modifiedState == state) {
            var tillable = original.call(instance, block);
            if (tillable != null && tillable != kilt$vanillaTillables.get(block))
                return tillable;

            modifiedState = state.getBlock().getToolModifiedState(state, context, ItemAbilities.HOE_TILL, false);
        }

        return modifiedState == null ? null : (V) Pair.<Predicate<UseOnContext>, Consumer<UseOnContext>>of(ctx -> true, changeIntoState(modifiedState));
    }

    @Override
    public boolean canPerformAction(ItemStack stack, ItemAbility toolAction) {
        return ItemAbilities.DEFAULT_HOE_ACTIONS.contains(toolAction);
    }
}
