// Changed for Vilt, 28 December 2026.
package xyz.bluspring.kilt.injects.world.item;

import java.util.Optional;
import java.util.function.BooleanSupplier;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.common.extensions.IBucketPickupExtension;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.FluidUtil;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.bluspring.kilt.injections.world.item.BucketItemInjection;
import xyz.bluspring.kilt.util.KiltHelper;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.BlockHitResult;

@Mixin(BucketItem.class)
public abstract class BucketItemInject extends Item implements BucketItemInjection {
    @Shadow public Fluid content;
    @Shadow public abstract boolean emptyContents(@Nullable Player player, Level level, BlockPos pos, @Nullable BlockHitResult result);

    public BucketItemInject(Properties properties) {
        super(properties);
    }

    @WrapOperation(method = "use", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/BucketPickup;getPickupSound()Ljava/util/Optional;"))
    private Optional<SoundEvent> kilt$tryUseStateAwarePickupSound(BucketPickup instance, Operation<Optional<SoundEvent>> original, @Local BlockState state) {
        if (KiltHelper.INSTANCE.hasMethodOverride(instance.getClass(), IBucketPickupExtension.class, "getPickupSound", BlockState.class)) {
            return instance.getPickupSound(state);
        }

        return original.call(instance);
    }

    @Definition(id = "blockState", local = @Local(type = BlockState.class))
    @Definition(id = "getBlock", method = "Lnet/minecraft/world/level/block/state/BlockState;getBlock()Lnet/minecraft/world/level/block/Block;")
    @Definition(id = "LiquidBlockContainer", type = LiquidBlockContainer.class)
    @Expression("blockState.getBlock() instanceof LiquidBlockContainer")
    @ModifyExpressionValue(method = "use", at = @At("MIXINEXTRAS:EXPRESSION"))
    private boolean kilt$tryCheckContainsFluid(boolean original, @Local(argsOnly = true) Player player, @Local(argsOnly = true) Level level, @Local(ordinal = 0) BlockPos pos, @Local BlockState state) {
        if (KiltHelper.INSTANCE.hasMethodOverride(this.getClass(), BucketItem.class, "canBlockContainFluid", Player.class, Level.class, BlockPos.class, BlockState.class)) {
            return this.canBlockContainFluid(player, level, pos, state);
        }

        return original;
    }

    @Definition(id = "content", field = "Lnet/minecraft/world/item/BucketItem;content:Lnet/minecraft/world/level/material/Fluid;")
    @Definition(id = "WATER", field = "Lnet/minecraft/world/level/material/Fluids;WATER:Lnet/minecraft/world/level/material/FlowingFluid;")
    @Expression("this.content == WATER")
    @ModifyExpressionValue(method = "use", at = @At("MIXINEXTRAS:EXPRESSION"))
    private boolean kilt$tryUseAlternativeFluidCheck(boolean original, @Local(argsOnly = true) Player player, @Local(argsOnly = true) Level level, @Local(ordinal = 0) BlockPos pos, @Local BlockState state) {
        if (KiltHelper.INSTANCE.hasMethodOverride(this.getClass(), BucketItem.class, "canBlockContainFluid", Player.class, Level.class, BlockPos.class, BlockState.class)) {
            return true;
        }

        return original || ((LiquidBlockContainer) state.getBlock()).canPlaceLiquid(player, level, pos, state, this.content);
    }

    @Unique
    private final ThreadLocal<ItemStack> kilt$container = new ThreadLocal<>();

    @Override
    public boolean emptyContents(@Nullable Player player, Level level, BlockPos pos, @Nullable BlockHitResult result, @Nullable ItemStack container) {
        return this.kilt$emptyWith(container, () -> this.emptyContents(player, level, pos, result));
    }

    @WrapOperation(method = "use", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/BucketItem;emptyContents(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/BlockHitResult;)Z"))
    private boolean kilt$emptyStack(BucketItem instance, @Nullable Player player, Level level, BlockPos pos, @Nullable BlockHitResult result, Operation<Boolean> original, @Local ItemStack container) {
        if (this.kilt$emptiesStackItself())
            return this.emptyContents(player, level, pos, result, container);

        return this.kilt$emptyWith(container, () -> original.call(instance, player, level, pos, result));
    }

    // It has found no room in the block that was clicked, and tries the one before it.
    @WrapOperation(method = "emptyContents(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/BlockHitResult;)Z", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/BucketItem;emptyContents(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/BlockHitResult;)Z"))
    private boolean kilt$emptySameStack(BucketItem instance, @Nullable Player player, Level level, BlockPos pos, @Nullable BlockHitResult result, Operation<Boolean> original) {
        if (this.kilt$emptiesStackItself())
            return this.emptyContents(player, level, pos, result, this.kilt$container.get());

        return original.call(instance, player, level, pos, result);
    }

    @Unique
    private boolean kilt$emptiesStackItself() {
        return KiltHelper.INSTANCE.hasMethodOverride(this.getClass(), BucketItem.class, "emptyContents", Player.class, Level.class, BlockPos.class, BlockHitResult.class, ItemStack.class);
    }

    @Unique
    private boolean kilt$emptyWith(@Nullable ItemStack container, BooleanSupplier empty) {
        ItemStack previous = this.kilt$container.get();
        this.kilt$container.set(container);

        try {
            return empty.getAsBoolean();
        } finally {
            this.kilt$container.set(previous);
        }
    }

    // Neo: the fluid's type says whether it can be placed here at all. For water and lava that is what the game does anyway.
    @Inject(method = "emptyContents(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/BlockHitResult;)Z", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;dimensionType()Lnet/minecraft/world/level/dimension/DimensionType;"), cancellable = true)
    private void kilt$vaporizeByType(@Nullable Player player, Level level, BlockPos pos, @Nullable BlockHitResult result, CallbackInfoReturnable<Boolean> cir) {
        FluidType type = this.content.neo$getFluidType();
        if (type.kilt$isWrapped || type.isVanilla() || this.kilt$container.get() == null)
            return;

        FluidUtil.getFluidContained(this.kilt$container.get()).filter(fluid -> type.isVaporizedOnPlacement(level, pos, fluid)).ifPresent(fluid -> {
            type.onVaporize(player, level, pos, fluid);
            cir.setReturnValue(true);
        });
    }

    @Definition(id = "content", field = "Lnet/minecraft/world/item/BucketItem;content:Lnet/minecraft/world/level/material/Fluid;")
    @Definition(id = "WATER", field = "Lnet/minecraft/world/level/material/Fluids;WATER:Lnet/minecraft/world/level/material/FlowingFluid;")
    @Expression("this.content == WATER")
    @ModifyExpressionValue(method = "emptyContents(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/BlockHitResult;)Z", at = @At("MIXINEXTRAS:EXPRESSION"))
    private boolean kilt$placeOtherFluidsInBlock(boolean original, @Local(argsOnly = true) Player player, @Local(argsOnly = true) Level level, @Local(argsOnly = true) BlockPos pos, @Local BlockState state) {
        return original || ((LiquidBlockContainer) state.getBlock()).canPlaceLiquid(player, level, pos, state, this.content);
    }

    @ModifyArg(method = "playEmptySound", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/LevelAccessor;playSound(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/core/BlockPos;Lnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V"), index = 2)
    private SoundEvent kilt$playSoundOfType(SoundEvent original, @Local(argsOnly = true) @Nullable Player player, @Local(argsOnly = true) LevelAccessor level, @Local(argsOnly = true) BlockPos pos) {
        FluidType type = this.content.neo$getFluidType();
        SoundEvent sound = type.kilt$isWrapped ? null : type.getSound(player, level, pos, SoundActions.BUCKET_EMPTY);
        return sound == null ? original : sound;
    }

    protected boolean canBlockContainFluid(@Nullable Player player, Level level, BlockPos pos, BlockState state) {
        return state.getBlock() instanceof LiquidBlockContainer && ((LiquidBlockContainer) state.getBlock()).canPlaceLiquid(player, level, pos, state, this.content);
    }
}
