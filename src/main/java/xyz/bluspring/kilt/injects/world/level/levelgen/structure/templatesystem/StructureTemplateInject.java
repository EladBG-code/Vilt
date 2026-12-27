// TRACKED HASH: 5520e72d813534639a4a101cffa56e6e9fe409b0
// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.world.level.levelgen.structure.templatesystem;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import javax.annotation.Nullable;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.bluspring.kilt.helpers.mixin.CreateStatic;
import xyz.bluspring.kilt.injections.world.level.levelgen.structure.templatesystem.StructureTemplateInjection;
import xyz.bluspring.kilt.util.KiltHelper;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.Vec3;

@Mixin(StructureTemplate.class)
public abstract class StructureTemplateInject implements StructureTemplateInjection {
    @CreateStatic
    private static Vec3 forge$transformedVec3d(StructurePlaceSettings placementIn, Vec3 pos) {
        return StructureTemplateInjection.transformedVec3d(placementIn, pos);
    }

    @CreateStatic
    private static List<StructureTemplate.StructureEntityInfo> forge$processEntityInfos(@Nullable StructureTemplate template, LevelAccessor level, BlockPos blockPos, StructurePlaceSettings structurePlaceSettings, List<StructureTemplate.StructureEntityInfo> structureEntityInfoList) {
        return StructureTemplateInjection.processEntityInfos(template, level, blockPos, structurePlaceSettings, structureEntityInfoList);
    }

    @Unique
    private static final ThreadLocal<StructureTemplate> kilt$template = new ThreadLocal<>();

    @Shadow @Final private List<StructureTemplate.StructureEntityInfo> entityInfoList;

    @Shadow
    private static Optional<Entity> createEntityIgnoreException(ServerLevelAccessor level, CompoundTag tag) {
        return Optional.empty();
    }

    @Shadow
    public static Vec3 transform(Vec3 target, Mirror mirror, Rotation rotation, BlockPos centerOffset) {
        return null;
    }

    @CreateStatic
    private static List<StructureTemplate.StructureBlockInfo> processBlockInfos(ServerLevelAccessor level, BlockPos pos, BlockPos pos2, StructurePlaceSettings structurePlaceSettings, List<StructureTemplate.StructureBlockInfo> list, @Nullable StructureTemplate template) {
        try {
            kilt$template.set(template);
            return StructureTemplate.processBlockInfos(level, pos, pos2, structurePlaceSettings, list);
        } finally {
            kilt$template.set(null);
        }
    }

    @WrapOperation(method = "processBlockInfos", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureProcessor;processBlock(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplate$StructureBlockInfo;Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplate$StructureBlockInfo;Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructurePlaceSettings;)Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplate$StructureBlockInfo;"))
    private static StructureTemplate.StructureBlockInfo kilt$useForgeProcess(StructureProcessor instance, LevelReader level, BlockPos offset, BlockPos pos, StructureTemplate.StructureBlockInfo blockInfo, StructureTemplate.StructureBlockInfo relativeBlockInfo, StructurePlaceSettings settings, Operation<StructureTemplate.StructureBlockInfo> original) {
        if (KiltHelper.INSTANCE.hasMethodOverrideWithReturnType(instance.getClass(), StructureProcessor.class, "process", StructureTemplate.StructureBlockInfo.class, LevelReader.class, BlockPos.class, BlockPos.class, StructureTemplate.StructureBlockInfo.class, StructureTemplate.StructureBlockInfo.class, StructurePlaceSettings.class, StructureTemplate.class))
            return instance.process(level, offset, pos, blockInfo, relativeBlockInfo, settings, kilt$template.get());
        else
            return original.call(instance, level, offset, pos, blockInfo, relativeBlockInfo, settings);
    }

    @WrapOperation(method = "placeInWorld", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplate;processBlockInfos(Lnet/minecraft/world/level/ServerLevelAccessor;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructurePlaceSettings;Ljava/util/List;)Ljava/util/List;"))
    private List<StructureTemplate.StructureBlockInfo> kilt$passTemplateToProcessors(ServerLevelAccessor level, BlockPos offset, BlockPos pos, StructurePlaceSettings settings, List<StructureTemplate.StructureBlockInfo> blockInfos, Operation<List<StructureTemplate.StructureBlockInfo>> original) {
        try {
            kilt$template.set((StructureTemplate) (Object) this);
            return original.call(level, offset, pos, settings, blockInfos);
        } finally {
            kilt$template.remove();
        }
    }

    @WrapOperation(method = "placeInWorld", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplate;placeEntities(Lnet/minecraft/world/level/ServerLevelAccessor;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/Mirror;Lnet/minecraft/world/level/block/Rotation;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/levelgen/structure/BoundingBox;Z)V"))
    private void kilt$placeProcessedEntities(StructureTemplate instance, ServerLevelAccessor level, BlockPos pos, Mirror mirror, Rotation rotation, BlockPos pivot, @Nullable BoundingBox boundingBox, boolean finalizeEntities, Operation<Void> original, @Local(argsOnly = true) StructurePlaceSettings settings) {
        for (StructureProcessor processor : settings.getProcessors()) {
            if (KiltHelper.INSTANCE.hasMethodOverride(processor.getClass(), StructureProcessor.class, "processEntity", LevelReader.class, BlockPos.class, StructureTemplate.StructureEntityInfo.class, StructureTemplate.StructureEntityInfo.class, StructurePlaceSettings.class, StructureTemplate.class)) {
                this.addEntitiesToWorld(level, pos, settings);
                return;
            }
        }

        original.call(instance, level, pos, mirror, rotation, pivot, boundingBox, finalizeEntities);
    }

    @Unique
    private void addEntitiesToWorld(ServerLevelAccessor level, BlockPos offset, StructurePlaceSettings settings) {
        for (StructureTemplate.StructureEntityInfo info : StructureTemplateInjection.processEntityInfos((StructureTemplate) (Object) this, level, offset, settings, this.entityInfoList)) {
            if (settings.getBoundingBox() != null && !settings.getBoundingBox().isInside(info.blockPos))
                continue;

            // Kilt: The processors were given places in the world, so nothing is left to turn or move but the entity itself.
            Vec3 pos = info.pos;
            CompoundTag tag = info.nbt.copy();
            ListTag posTag = new ListTag();
            posTag.add(DoubleTag.valueOf(pos.x));
            posTag.add(DoubleTag.valueOf(pos.y));
            posTag.add(DoubleTag.valueOf(pos.z));
            tag.put("Pos", posTag);
            tag.remove("UUID");

            createEntityIgnoreException(level, tag).ifPresent(entity -> {
                float yaw = entity.rotate(settings.getRotation());
                yaw += entity.mirror(settings.getMirror()) - entity.getYRot();
                entity.moveTo(pos.x, pos.y, pos.z, yaw, entity.getXRot());

                if (settings.shouldFinalizeEntities() && entity instanceof Mob mob) {
                    mob.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(pos)), MobSpawnType.STRUCTURE, null);
                }

                level.addFreshEntityWithPassengers(entity);
            });
        }
    }

    @Mixin(StructureTemplate.Palette.class)
    public abstract static class PaletteInject {
        @Mutable @Shadow @Final private Map<Block, List<StructureTemplate.StructureBlockInfo>> cache;

        @Inject(method = "<init>", at = @At("TAIL"))
        private void kilt$wrapWithConcurrentMap(CallbackInfo ci) {
            // Kilt: We want to make sure we retain any data added in here, just in case any mods added stuff in already.
            this.cache = new ConcurrentHashMap<>(this.cache);
        }
    }
}
