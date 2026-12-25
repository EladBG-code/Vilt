// Written for Vilt, 25 December 2026.
package xyz.bluspring.kilt.mixin.compat.sodium;

import java.util.Objects;

import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.caffeinemc.mods.sodium.client.services.SodiumModelData;
import net.caffeinemc.mods.sodium.client.world.LevelSlice;
import net.caffeinemc.mods.sodium.client.world.SodiumAuxiliaryLightManager;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.common.extensions.IBlockAndTintGetterExtension;
import net.neoforged.neoforge.common.extensions.IBlockGetterExtension;
import net.neoforged.neoforge.common.world.AuxiliaryLightManager;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;

/**
 * Sodium builds chunk meshes from a {@link LevelSlice} and not from the level itself. A NeoForge mod that asks for model
 * data, light or shade while a chunk is being built therefore asks the slice, and this answers from what the slice holds.
 */
@IfModLoaded("sodium")
@Mixin(LevelSlice.class)
public abstract class LevelSliceMixin implements IBlockGetterExtension, IBlockAndTintGetterExtension {
    @Shadow @Final private ClientLevel level;
    @Shadow @Final private SodiumAuxiliaryLightManager[] auxLightManager;
    @Shadow private int originBlockX;
    @Shadow private int originBlockZ;

    @Shadow public abstract SodiumModelData getPlatformModelData(BlockPos pos);

    @Shadow
    public static int getLocalSectionIndex(int x, int y, int z) {
        throw new AssertionError();
    }

    @Override
    public float getShade(float normalX, float normalY, float normalZ, boolean shade) {
        return this.level.getShade(normalX, normalY, normalZ, shade);
    }

    @Override
    public ModelData getModelData(BlockPos pos) {
        // ModelData is a SodiumModelData here (see ModelDataMixin), so this is the very object NeoForge's manager had.
        return Objects.requireNonNullElse((ModelData) (Object) this.getPlatformModelData(pos), ModelData.EMPTY);
    }

    /**
     * The one for a block needs nothing of its own: NeoForge's asks this one. All the sections of a chunk share the chunk's
     * light manager, so the lowest one in the slice answers for the whole chunk.
     */
    @Override
    public @Nullable AuxiliaryLightManager getAuxLightManager(ChunkPos chunk) {
        int fromWest = chunk.x - SectionPos.blockToSectionCoord(this.originBlockX);
        int fromNorth = chunk.z - SectionPos.blockToSectionCoord(this.originBlockZ);

        return (AuxiliaryLightManager) this.auxLightManager[getLocalSectionIndex(fromWest, 0, fromNorth)];
    }
}
