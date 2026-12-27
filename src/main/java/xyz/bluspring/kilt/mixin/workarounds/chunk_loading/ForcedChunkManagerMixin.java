// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.mixin.workarounds.chunk_loading;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.neoforged.neoforge.common.world.chunk.ForcedChunkManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import net.minecraft.world.level.ForcedChunksSavedData;

/**
 * A level without players goes on ticking while chunks in it are held. This method was compiled against Porting Lib's
 * two trackers of the same names, so it never saw the chunks that NeoForge mods hold.
 */
@Mixin(ForcedChunkManager.class)
public abstract class ForcedChunkManagerMixin {
    @ModifyReturnValue(method = "hasForcedChunks", at = @At("TAIL"))
    private static boolean kilt$countChunksOfNeoForgeMods(boolean original, @Local ForcedChunksSavedData data) {
        return original || !data.neo$getBlockForcedChunks().isEmpty() || !data.neo$getEntityForcedChunks().isEmpty();
    }
}
