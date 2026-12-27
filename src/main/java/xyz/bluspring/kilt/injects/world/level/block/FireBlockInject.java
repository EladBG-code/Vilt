// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.world.level.block;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.extensions.IBlockExtension;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.bluspring.kilt.helpers.mixin.GameMethod;
import xyz.bluspring.kilt.injections.world.level.block.FireBlockInjection;
import xyz.bluspring.kilt.util.KiltHelper;

@Mixin(FireBlock.class)
public abstract class FireBlockInject extends BaseFireBlock implements FireBlockInjection {
    @Shadow protected abstract void checkBurnOut(Level level, BlockPos pos, int chance, RandomSource random, int age);
    @Shadow protected abstract BlockState getStateWithAge(LevelAccessor level, BlockPos pos, int age);
    @Shadow protected abstract int getBurnOdds(BlockState state);

    private final ThreadLocal<Direction> kilt$face = new ThreadLocal<>();

    public FireBlockInject(Properties properties, float fireDamage) {
        super(properties, fireDamage);
    }

    @WrapOperation(method = "getStateForPlacement(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/FireBlock;canBurn(Lnet/minecraft/world/level/block/state/BlockState;)Z", ordinal = 0))
    private boolean kilt$checkCanCatchFire(FireBlock instance, BlockState state, Operation<Boolean> original, @Local(argsOnly = true) BlockGetter level, @Local(argsOnly = true) BlockPos pos) {
        return kilt$asksBlock(instance, state) ? instance.canCatchFire(level, pos.below(), Direction.UP) : original.call(instance, state);
    }

    @WrapOperation(method = "getStateForPlacement(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/FireBlock;canBurn(Lnet/minecraft/world/level/block/state/BlockState;)Z", ordinal = 1))
    private boolean kilt$checkCanCatchFire(FireBlock instance, BlockState state, Operation<Boolean> original, @Local(argsOnly = true) BlockGetter level, @Local(argsOnly = true) BlockPos pos, @Local Direction direction) {
        return kilt$asksBlock(instance, state) ? instance.canCatchFire(level, pos.relative(direction), direction.getOpposite()) : original.call(instance, state);
    }

    @WrapOperation(method = "isValidFireLocation", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/FireBlock;canBurn(Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private boolean kilt$checkCanCatchFireNearby(FireBlock instance, BlockState state, Operation<Boolean> original, @Local(argsOnly = true) BlockGetter level, @Local(argsOnly = true) BlockPos pos, @Local Direction direction) {
        return kilt$asksBlock(instance, state) ? instance.canCatchFire(level, pos.relative(direction), direction.getOpposite()) : original.call(instance, state);
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;is(Lnet/minecraft/tags/TagKey;)Z", ordinal = 0))
    private boolean kilt$checkIsFireSource(BlockState instance, TagKey<Block> tagKey, Operation<Boolean> original, @Local(argsOnly = true) ServerLevel level, @Local(argsOnly = true) BlockPos pos) {
        if (KiltHelper.INSTANCE.hasMethodOverride(instance.getBlock().getClass(), IBlockExtension.class, "isFireSource", BlockState.class, LevelReader.class, BlockPos.class, Direction.class)) {
            return instance.isFireSource(level, pos.below(), Direction.UP);
        }

        return original.call(instance, tagKey);
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/FireBlock;canBurn(Lnet/minecraft/world/level/block/state/BlockState;)Z", ordinal = 0))
    private boolean kilt$checkCanCatchFireTick(FireBlock instance, BlockState state, Operation<Boolean> original, @Local(argsOnly = true) ServerLevel level, @Local(argsOnly = true) BlockPos pos) {
        return kilt$asksBlock(instance, state) ? instance.canCatchFire(level, pos.below(), Direction.UP) : original.call(instance, state);
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/FireBlock;checkBurnOut(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;ILnet/minecraft/util/RandomSource;I)V"))
    private void kilt$setDirection(FireBlock instance, Level level, BlockPos pos, int chance, RandomSource random, int age, Operation<Void> original, @Local(argsOnly = true) BlockPos firePos) {
        var face = Direction.fromDelta(firePos.getX() - pos.getX(), firePos.getY() - pos.getY(), firePos.getZ() - pos.getZ());
        if (face == null) {
            original.call(instance, level, pos, chance, random, age);
            return;
        }

        this.checkBurnOut(level, pos, chance, random, age, face);
    }

    /** NeoForge's version, which knows the side that the fire comes from. */
    private void checkBurnOut(Level level, BlockPos pos, int chance, RandomSource random, int age, Direction face) {
        if (GameMethod.isChanged()) {
            kilt$face.set(face);
            this.checkBurnOut(level, pos, chance, random, age);
            kilt$face.remove();
            return;
        }

        int odds = level.getBlockState(pos).getFlammability(level, pos, face);
        if ((Object) this != Blocks.FIRE)
            odds = kilt$checkOwnList(level.getBlockState(pos), odds);

        if (random.nextInt(chance) < odds) {
            BlockState state = level.getBlockState(pos);
            state.onCaughtFire(level, pos, face, null);

            if (random.nextInt(age + 10) < 5 && !level.isRainingAt(pos)) {
                int newAge = Math.min(age + random.nextInt(5) / 4, 15);
                level.setBlock(pos, this.getStateWithAge(level, pos, newAge), 3);
            } else {
                level.removeBlock(pos, false);
            }
        }
    }

    /** NeoForge asks only Minecraft's fire what burns. The fire of a Fabric mod can have a list of its own. */
    @Unique
    private int kilt$checkOwnList(BlockState state, int odds) {
        return kilt$hasOwnFlammability(state.getBlock()) ? odds : this.getBurnOdds(state);
    }

    @WrapOperation(method = "checkBurnOut", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/FireBlock;getBurnOdds(Lnet/minecraft/world/level/block/state/BlockState;)I"))
    private int kilt$checkFlammability(FireBlock instance, BlockState state, Operation<Integer> original, @Local(argsOnly = true) Level level, @Local(argsOnly = true) BlockPos pos) {
        if (kilt$hasOwnFlammability(state.getBlock())) {
            return state.getFlammability(level, pos, kilt$face.get());
        }

        return original.call(instance, state);
    }

    @Unique
    private static boolean kilt$hasOwnFlammability(Block block) {
        return KiltHelper.INSTANCE.hasMethodOverride(block.getClass(), IBlockExtension.class, "getFlammability", BlockState.class, BlockGetter.class, BlockPos.class, Direction.class);
    }

    /** NeoForge always asks the block. Minecraft goes by the list of the fire itself, which is right for every block without a word of its own. */
    @Unique
    private static boolean kilt$asksBlock(FireBlock fire, BlockState state) {
        return kilt$hasOwnFlammability(state.getBlock())
            || KiltHelper.INSTANCE.hasMethodOverride(state.getBlock().getClass(), IBlockExtension.class, "isFlammable", BlockState.class, BlockGetter.class, BlockPos.class, Direction.class)
            || KiltHelper.INSTANCE.hasMethodOverride(fire.getClass(), FireBlock.class, "canCatchFire", BlockGetter.class, BlockPos.class, Direction.class);
    }

    @WrapOperation(method = "checkBurnOut", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;getBlock()Lnet/minecraft/world/level/block/Block;"))
    private Block kilt$callCaughtFire(BlockState instance, Operation<Block> original, @Local(argsOnly = true) Level level, @Local(argsOnly = true) BlockPos pos) {
        var block = original.call(instance);

        if (block == null)
            return null;

        if (KiltHelper.INSTANCE.hasMethodOverride(block.getClass(), IBlockExtension.class, "onCaughtFire", BlockState.class, Level.class, BlockPos.class, Direction.class, LivingEntity.class)) {
            instance.onCaughtFire(level, pos, kilt$face.get(), null);
            return null;
        }

        return block;
    }

    @WrapOperation(method = "getIgniteOdds(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;)I", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/FireBlock;getIgniteOdds(Lnet/minecraft/world/level/block/state/BlockState;)I"))
    private int kilt$tryCheckFireSpreadSpeed(FireBlock instance, BlockState state, Operation<Integer> original, @Local(argsOnly = true) LevelReader level, @Local(argsOnly = true) BlockPos pos, @Local Direction direction) {
        if (KiltHelper.INSTANCE.hasMethodOverride(state.getBlock().getClass(), IBlockExtension.class, "getFireSpreadSpeed", BlockState.class, BlockGetter.class, BlockPos.class, Direction.class)) {
            return state.getFireSpreadSpeed(level, pos.relative(direction), direction.getOpposite());
        }

        return original.call(instance, state);
    }

    @Inject(method = "setFlammable", at = @At("HEAD"))
    private void kilt$avoidSettingAirOnFire(Block block, int encouragement, int flammability, CallbackInfo ci) {
        if (block == Blocks.AIR)
            throw new IllegalArgumentException("Tried to set air on fire!");
    }

    @Override
    public boolean canCatchFire(BlockGetter level, BlockPos pos, Direction face) {
        return level.getBlockState(pos).isFlammable(level, pos, face);
    }
}