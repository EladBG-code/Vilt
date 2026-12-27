// TRACKED HASH: a21056576fc73d9bb232df2f44147986d9f61768
// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.world.item;

import java.util.Optional;
import java.util.function.Supplier;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.fabricators_of_create.porting_lib.tool.ItemAbilityHooks;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.registries.datamaps.builtin.NeoForgeDataMaps;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.bluspring.kilt.helpers.mixin.CreateStatic;
import xyz.bluspring.kilt.helpers.mixin.GameMethod;
import xyz.bluspring.kilt.injections.world.item.AxeItemInjection;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

@Mixin(AxeItem.class)
public abstract class AxeItemInject extends DiggerItem implements AxeItemInjection {
    public AxeItemInject(Tier tier, TagKey<Block> blocks, Properties properties) {
        super(tier, blocks, properties);
    }

    @Shadow
    protected abstract Optional<BlockState> evaluateNewBlockState(Level level, BlockPos pos, @Nullable Player player, BlockState state);

    @Shadow
    protected abstract Optional<BlockState> getStripped(BlockState state);

    private ThreadLocal<UseOnContext> kilt$useOnContext = ThreadLocal.withInitial(() -> null);

    @WrapOperation(method = "useOn", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/AxeItem;evaluateNewBlockState(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/block/state/BlockState;)Ljava/util/Optional;"))
    private Optional<BlockState> kilt$tryUseToolModifiedState(AxeItem instance, Level level, BlockPos pos, Player player, BlockState state, Operation<Optional<BlockState>> original, @Local(argsOnly = true) UseOnContext context) {
        return this.evaluateNewBlockState(level, pos, player, state, context);
    }

    // Kilt: NeoForge's version, which knows how the axe is used and asks its event and the block. The code is Minecraft's own.
    private Optional<BlockState> evaluateNewBlockState(Level level, BlockPos pos, @Nullable Player player, BlockState state, UseOnContext context) {
        if (GameMethod.isChanged()) {
            this.kilt$useOnContext.set(context);
            try {
                return this.evaluateNewBlockState(level, pos, player, state);
            } finally {
                this.kilt$useOnContext.remove();
            }
        }

        Optional<BlockState> stripped = this.kilt$findStripped(state, context);
        if (stripped.isPresent()) {
            level.playSound(player, pos, SoundEvents.AXE_STRIP, SoundSource.BLOCKS, 1.0F, 1.0F);
            return stripped;
        } else {
            Optional<BlockState> scraped = kilt$findScraped(state, context);
            if (scraped.isPresent()) {
                level.playSound(player, pos, SoundEvents.AXE_SCRAPE, SoundSource.BLOCKS, 1.0F, 1.0F);
                level.levelEvent(player, 3005, pos, 0);
                return scraped;
            } else {
                Optional<BlockState> unwaxed = kilt$askMods(state, context, ItemAbilities.AXE_WAX_OFF, Optional::empty);
                if (unwaxed.isPresent()) {
                    level.playSound(player, pos, SoundEvents.AXE_WAX_OFF, SoundSource.BLOCKS, 1.0F, 1.0F);
                    level.levelEvent(player, 3004, pos, 0);
                    return unwaxed;
                } else {
                    return Optional.empty();
                }
            }
        }
    }

    // Kilt: NeoForge doesn't use getStripped, but a Fabric mod may have changed it for its own blocks.
    @Unique
    private Optional<BlockState> kilt$findStripped(BlockState state, UseOnContext context) {
        BlockState eventState = ItemAbilityHooks.onToolUse(state, context, io.github.fabricators_of_create.porting_lib.tool.ItemAbilities.AXE_STRIP, false);
        if (eventState != state)
            return Optional.ofNullable(eventState);

        return kilt$askMods(state, context, ItemAbilities.AXE_STRIP, () -> GameMethod.isChanged() ? this.getStripped(state) : Optional.empty());
    }

    @Unique
    private static Optional<BlockState> kilt$findScraped(BlockState state, UseOnContext context) {
        BlockState eventState = ItemAbilityHooks.onToolUse(state, context, io.github.fabricators_of_create.porting_lib.tool.ItemAbilities.AXE_SCRAPE, false);
        if (eventState != state)
            return Optional.ofNullable(eventState);

        return kilt$askMods(state, context, ItemAbilities.AXE_SCRAPE, Optional::empty);
    }

    /**
     * What BlockState.getToolModifiedState does. It has the same answer for a mod that forbids the use of the axe and for a block
     * that has nothing to say, and only the second may go on to what Fabric mods know.
     */
    @Unique
    private static Optional<BlockState> kilt$askMods(BlockState state, @Nullable UseOnContext context, ItemAbility ability, Supplier<Optional<BlockState>> original) {
        // Kilt: No axe was used, a mod calls Minecraft's version by itself.
        if (context == null)
            return original.get();

        BlockState eventState = EventHooks.onToolUse(state, context, ability, false);
        if (eventState != state)
            return Optional.ofNullable(eventState);

        BlockState blockState = state.getBlock().getToolModifiedState(state, context, ability, false);
        return blockState != null ? Optional.of(blockState) : original.get();
    }

    @WrapOperation(method = "evaluateNewBlockState(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/block/state/BlockState;)Ljava/util/Optional;", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/AxeItem;getStripped(Lnet/minecraft/world/level/block/state/BlockState;)Ljava/util/Optional;"))
    private Optional<BlockState> tryToUseStrippedAbility(AxeItem instance, BlockState unstrippedState, Operation<Optional<BlockState>> original) {
        return kilt$askMods(unstrippedState, this.kilt$useOnContext.get(), ItemAbilities.AXE_STRIP, () -> original.call(instance, unstrippedState));
    }

    @WrapOperation(method = "evaluateNewBlockState(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/block/state/BlockState;)Ljava/util/Optional;", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/WeatheringCopper;getPrevious(Lnet/minecraft/world/level/block/state/BlockState;)Ljava/util/Optional;"))
    private Optional<BlockState> tryToUseScrapeAbility(BlockState state, Operation<Optional<BlockState>> original) {
        return kilt$askMods(state, this.kilt$useOnContext.get(), ItemAbilities.AXE_SCRAPE, () -> original.call(state));
    }

    @Definition(id = "ofNullable", method = "Ljava/util/Optional;ofNullable(Ljava/lang/Object;)Ljava/util/Optional;")
    @Definition(id = "map", method = "Ljava/util/Optional;map(Ljava/util/function/Function;)Ljava/util/Optional;")
    @Expression("ofNullable(?).map(?)")
    @ModifyExpressionValue(method = "evaluateNewBlockState(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/block/state/BlockState;)Ljava/util/Optional;", at = @At("MIXINEXTRAS:EXPRESSION"))
    private Optional<BlockState> tryToUseWaxOffAbility(Optional<BlockState> original, @Local(argsOnly = true) BlockState state) {
        return kilt$askMods(state, this.kilt$useOnContext.get(), ItemAbilities.AXE_WAX_OFF, () -> original);
    }

    @Inject(method = "getStripped", at = @At("HEAD"), cancellable = true)
    private void kilt$tryGetStrippedFromDataMap(BlockState state, CallbackInfoReturnable<Optional<BlockState>> cir) {
        var strippable = state.getBlock().builtInRegistryHolder().getData(NeoForgeDataMaps.STRIPPABLES);

        if (strippable != null)
            cir.setReturnValue(Optional.of(strippable.strippedBlock().withPropertiesOf(state)));
    }

    @CreateStatic
    private static BlockState getAxeStrippingState(BlockState originalState) {
        return AxeItemInjection.getAxeStrippingState(originalState);
    }

    @Override
    public boolean canPerformAction(ItemStack stack, ItemAbility toolAction) {
        return ItemAbilities.DEFAULT_AXE_ACTIONS.contains(toolAction);
    }
}
