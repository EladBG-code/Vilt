// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.world.level.block;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.neoforged.neoforge.client.extensions.common.IClientBlockExtensions;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.extensions.IBlockExtension;
import net.neoforged.neoforge.registries.GameData;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.bluspring.kilt.injections.world.level.block.BlockInjection;
import xyz.bluspring.kilt.util.KiltHelper;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.IdMapper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

@Mixin(Block.class)
public abstract class BlockInject implements BlockInjection {
    @Shadow @Final @Mutable public static IdMapper<BlockState> BLOCK_STATE_REGISTRY;

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void kilt$useBlockStateIdMap(CallbackInfo ci) {
        BLOCK_STATE_REGISTRY = GameData.getBlockStateIDMap();
    }

    // Every side of every block comes by here when a section is built, so nothing is made for the question.
    @ModifyExpressionValue(method = "shouldRenderFace", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;skipRendering(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/Direction;)Z"))
    private static boolean kilt$checkSupportsExternalHiding(boolean skips, BlockState state, BlockGetter level, BlockPos offset, Direction face, BlockPos pos, @Local(ordinal = 1) BlockState neighbor) {
        return skips || (neighbor.hidesNeighborFace(level, pos, state, face.getOpposite()) && state.supportsExternalFaceHiding());
    }

    @Inject(method = "dropResources(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/Block;getDrops(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;)Ljava/util/List;"))
    private static void kilt$beginCapturingDrops(BlockState state, Level level, BlockPos pos, CallbackInfo ci) {
        beginCapturingDrops();
    }

    @WrapOperation(method = "dropResources(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;spawnAfterBreak(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/item/ItemStack;Z)V"))
    private static void kilt$handleBlockDrops(BlockState instance, ServerLevel level, BlockPos pos, ItemStack stack, boolean b, Operation<Void> original) {
        var captured = kilt$takeCapturedDrops(level);
        CommonHooks.kilt$handleBlockDrops(level, pos, instance, null, captured, null, ItemStack.EMPTY, () -> original.call(instance, level, pos, stack, b && !kilt$tellsExperience(instance)));
    }

    @Inject(method = "dropResources(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/Block;getDrops(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;)Ljava/util/List;"))
    private static void kilt$beginCapturingDrops(BlockState state, LevelAccessor level, BlockPos pos, BlockEntity blockEntity, CallbackInfo ci) {
        beginCapturingDrops();
    }

    @WrapOperation(method = "dropResources(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;spawnAfterBreak(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/item/ItemStack;Z)V"))
    private static void kilt$handleBlockDrops(BlockState instance, ServerLevel level, BlockPos pos, ItemStack stack, boolean b, Operation<Void> original, @Local(argsOnly = true) BlockEntity blockEntity) {
        var captured = kilt$takeCapturedDrops(level);
        CommonHooks.kilt$handleBlockDrops(level, pos, instance, blockEntity, captured, null, ItemStack.EMPTY, () -> original.call(instance, level, pos, stack, b && !kilt$tellsExperience(instance)));
    }

    @Inject(method = "dropResources(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/Block;getDrops(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;)Ljava/util/List;"))
    private static void kilt$beginCapturingDrops(BlockState state, Level level, BlockPos pos, BlockEntity blockEntity, Entity entity, ItemStack tool, CallbackInfo ci) {
        beginCapturingDrops();
    }

    @WrapOperation(method = "dropResources(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;spawnAfterBreak(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/item/ItemStack;Z)V"))
    private static void kilt$handleBlockDrops(BlockState instance, ServerLevel level, BlockPos pos, ItemStack stack, boolean b, Operation<Void> original, @Local(argsOnly = true) BlockEntity blockEntity, @Local(argsOnly = true) Entity entity) {
        var captured = kilt$takeCapturedDrops(level);
        CommonHooks.kilt$handleBlockDrops(level, pos, instance, blockEntity, captured, entity, stack, () -> original.call(instance, level, pos, stack, b && !kilt$tellsExperience(instance)));
    }

    @ModifyExpressionValue(method = "popResource(Lnet/minecraft/world/level/Level;Ljava/util/function/Supplier;Lnet/minecraft/world/item/ItemStack;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/GameRules;getBoolean(Lnet/minecraft/world/level/GameRules$Key;)Z"))
    private static boolean kilt$checkIsRestoringBlockSnapshots(boolean original, @Local(argsOnly = true) Level level) {
        return original && !level.kilt$getRestoringBlockSnapshots();
    }

    @WrapOperation(method = "popResource(Lnet/minecraft/world/level/Level;Ljava/util/function/Supplier;Lnet/minecraft/world/item/ItemStack;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean kilt$tryCaptureResourceDrops(Level instance, Entity entity, Operation<Boolean> original) {
        if (capturedDrops != null && entity instanceof ItemEntity itemEntity) {
            capturedDrops.add(itemEntity);
            kilt$howToDrop.put(itemEntity, () -> original.call(instance, entity));
            return true;
        }

        return original.call(instance, entity);
    }

    @ModifyExpressionValue(method = "popExperience", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/GameRules;getBoolean(Lnet/minecraft/world/level/GameRules$Key;)Z"))
    private boolean kilt$checkIsRestoringBlockSnapshots(boolean original, @Local(argsOnly = true) ServerLevel level) {
        return original && !level.kilt$getRestoringBlockSnapshots();
    }

    /** NeoForge's list of what a block drops, while it is held back for the event. */
    @Unique @Nullable
    private static List<ItemEntity> capturedDrops = null;

    /** Fabric mods can change how a drop comes into the world, so each one still goes the way it would have gone. */
    @Unique
    private static final Map<ItemEntity, Runnable> kilt$howToDrop = new IdentityHashMap<>();

    private static void beginCapturingDrops() {
        capturedDrops = new ArrayList<>();
    }

    private static List<ItemEntity> stopCapturingDrops() {
        List<ItemEntity> drops = capturedDrops;
        capturedDrops = null;
        return drops;
    }

    @Unique
    private static Map<ItemEntity, Runnable> kilt$takeCapturedDrops(ServerLevel level) {
        Map<ItemEntity, Runnable> drops = new LinkedHashMap<>();
        for (ItemEntity drop : stopCapturingDrops())
            drops.put(drop, kilt$howToDrop.getOrDefault(drop, () -> level.addFreshEntity(drop)));
        kilt$howToDrop.clear();
        return drops;
    }

    /** The experience of such a block is given out by the event, where mods can see and change it, and not by the block. */
    @Unique
    private static boolean kilt$tellsExperience(BlockState state) {
        return KiltHelper.INSTANCE.hasMethodOverride(state.getBlock().getClass(), IBlockExtension.class, "getExpDrop", BlockState.class, LevelAccessor.class, BlockPos.class, BlockEntity.class, Entity.class, ItemStack.class);
    }

    @Override
    public void initializeClient(Consumer<IClientBlockExtensions> consumer) {
    }
}
