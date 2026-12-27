// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.world.level;

import net.neoforged.neoforge.common.world.chunk.ForcedChunkManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ForcedChunksSavedData;

import java.util.UUID;

/**
 * NeoForge's two methods. They have a mixin of their own because Porting Lib gives the class two methods with the same
 * names and its own type, and one source file cannot have both.
 */
@Mixin(ForcedChunksSavedData.class)
public abstract class ForcedChunksSavedDataTrackersInject {
    @Shadow(remap = false) @Final private ForcedChunkManager.TicketTracker<BlockPos> blockForcedChunks;
    @Shadow(remap = false) @Final private ForcedChunkManager.TicketTracker<UUID> entityForcedChunks;

    public ForcedChunkManager.TicketTracker<BlockPos> getBlockForcedChunks() {
        return this.blockForcedChunks;
    }

    public ForcedChunkManager.TicketTracker<UUID> getEntityForcedChunks() {
        return this.entityForcedChunks;
    }
}
