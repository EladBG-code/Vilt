// Changed for Vilt, 28 December 2026.
package xyz.bluspring.kilt.injects.world.item;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.function.BooleanSupplier;
import net.neoforged.neoforge.event.EventHooks;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.bluspring.kilt.helpers.mixin.CreateStatic;
import xyz.bluspring.kilt.helpers.mixin.OpenHandler;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

@Mixin(BoneMealItem.class)
public abstract class BoneMealItemInject extends Item {
    @Shadow
    public static boolean growCrop(ItemStack stack, Level level, BlockPos pos) {
        throw new UnsupportedOperationException("Implemented via mixin");
    }

    @Unique private static final ThreadLocal<Player> kilt$playerRef = new ThreadLocal<>();

    public BoneMealItemInject(Properties properties) {
        super(properties);
    }

    @Definition(id = "blockState", local = @Local(type = BlockState.class))
    @Definition(id = "level", local = @Local(type = Level.class, argsOnly = true))
    @Definition(id = "getBlockState", method = "Lnet/minecraft/world/level/Level;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;")
    @Expression("blockState = level.getBlockState(?)")
    @Inject(method = "growCrop", at = @At(value = "MIXINEXTRAS:EXPRESSION", shift = At.Shift.AFTER), cancellable = true)
    private static void kilt$fireBoneMealEvent(ItemStack stack, Level level, BlockPos pos, CallbackInfoReturnable<Boolean> cir, @Local BlockState state) {
        var event = EventHooks.fireBonemealEvent(kilt$playerRef.get(), level, pos, state, stack);
        if (event.isCanceled())
            cir.setReturnValue(event.isSuccessful());
    }

    @WrapOperation(method = "useOn", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/BoneMealItem;growCrop(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Z"))
    private boolean kilt$rememberPlayer(ItemStack stack, Level level, BlockPos pos, Operation<Boolean> original, @Local(argsOnly = true) UseOnContext context) {
        if (OpenHandler.isOpen())
            return applyBonemeal(stack, level, pos, context.getPlayer());

        return kilt$growFor(context.getPlayer(), () -> original.call(stack, level, pos));
    }

    @CreateStatic
    private static boolean applyBonemeal(ItemStack stack, Level level, BlockPos pos, @Nullable Player player) {
        return kilt$growFor(player, () -> growCrop(stack, level, pos));
    }

    @Unique
    private static boolean kilt$growFor(@Nullable Player player, BooleanSupplier grow) {
        Player previous = kilt$playerRef.get();
        kilt$playerRef.set(player);

        try {
            return grow.getAsBoolean();
        } finally {
            kilt$playerRef.set(previous);
        }
    }
}
