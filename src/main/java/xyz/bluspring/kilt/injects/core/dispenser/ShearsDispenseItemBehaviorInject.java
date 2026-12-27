// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.core.dispenser;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.IShearable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.bluspring.kilt.helpers.mixin.GameMethod;

import net.minecraft.core.BlockPos;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.ShearsDispenseItemBehavior;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Shearable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;

@Mixin(ShearsDispenseItemBehavior.class)
public abstract class ShearsDispenseItemBehaviorInject {
    @Shadow private static boolean tryShearLivingEntity(ServerLevel serverLevel, BlockPos blockPos) {
        throw new IllegalStateException();
    }

    @WrapOperation(method = "execute", at = @At(value = "INVOKE", target = "Lnet/minecraft/core/dispenser/ShearsDispenseItemBehavior;tryShearBeehive(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;)Z"))
    private boolean kilt$tryUseNeoDispenseHook(ServerLevel serverLevel, BlockPos blockPos, Operation<Boolean> original, @Local(argsOnly = true) BlockSource source, @Local(argsOnly = true) ItemStack stack) {
        return CommonHooks.tryDispenseShearsHarvestBlock(source, stack, serverLevel, blockPos) || original.call(serverLevel, blockPos);
    }

    @WrapOperation(method = "execute", at = @At(value = "INVOKE", target = "Lnet/minecraft/core/dispenser/ShearsDispenseItemBehavior;tryShearLivingEntity(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;)Z"))
    private boolean kilt$tryUseForgeShearable(ServerLevel serverLevel, BlockPos blockPos, Operation<Boolean> original, @Local(argsOnly = true) ItemStack stack) {
        return tryShearLivingEntity(serverLevel, blockPos, stack);
    }

    @Unique private static final ThreadLocal<ItemStack> kilt$currentStack = new ThreadLocal<>();

    /** NeoForge's version, which knows the shears. */
    private static boolean tryShearLivingEntity(ServerLevel level, BlockPos pos, ItemStack stack) {
        if (GameMethod.isChanged()) {
            kilt$currentStack.set(stack);
            var value = tryShearLivingEntity(level, pos);
            kilt$currentStack.remove();
            return value;
        }

        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, new AABB(pos), EntitySelector.NO_SPECTATORS)) {
            if (kilt$shear(entity, level, pos, stack)) {
                level.gameEvent(null, GameEvent.SHEAR, pos);
                return true;
            }
        }

        return false;
    }

    @Unique
    private static boolean kilt$shear(LivingEntity entity, ServerLevel level, BlockPos pos, ItemStack stack) {
        if (entity instanceof IShearable shearable) {
            if (!shearable.isShearable(null, stack, level, pos))
                return false;

            shearable.onSheared(null, stack, level, pos)
                .forEach(drop -> shearable.spawnShearedDrop(level, pos, drop));
            return true;
        }

        // The mobs of Fabric mods have Porting Lib's interface or only Minecraft's.
        if (entity instanceof io.github.fabricators_of_create.porting_lib.entity.extensions.IShearable shearable) {
            if (!shearable.isShearable(null, stack, level, pos))
                return false;

            shearable.onSheared(null, stack, level, pos)
                .forEach(drop -> shearable.spawnShearedDrop(level, pos, drop));
            return true;
        }

        if (entity instanceof Shearable shearable && shearable.readyForShearing()) {
            shearable.shear(SoundSource.BLOCKS);
            return true;
        }

        return false;
    }

    /** The same in Minecraft's version, for when a Fabric mod changes that one. */
    @Definition(id = "livingEntity", local = @Local(type = LivingEntity.class))
    @Definition(id = "Shearable", type = Shearable.class)
    @Expression("livingEntity instanceof Shearable")
    @Inject(method = "tryShearLivingEntity", at = @At("MIXINEXTRAS:EXPRESSION"), cancellable = true)
    private static void kilt$tryUseNeoShearable(ServerLevel level, BlockPos pos, CallbackInfoReturnable<Boolean> cir, @Local LivingEntity entity) {
        var stack = kilt$currentStack.get();
        if (stack != null && kilt$shear(entity, level, pos, stack)) {
            level.gameEvent(null, GameEvent.SHEAR, pos);
            cir.setReturnValue(true);
        }
    }
}
