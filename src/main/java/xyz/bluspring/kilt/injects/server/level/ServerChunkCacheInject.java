// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.server.level;

import com.llamalad7.mixinextras.sugar.Local;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.bluspring.kilt.helpers.LoadingChunks;
import xyz.bluspring.kilt.injections.server.level.ServerChunkCacheInjection;

import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;

@Mixin(ServerChunkCache.class)
public abstract class ServerChunkCacheInject implements ServerChunkCacheInjection {
    @Shadow @Final Thread mainThread;
    @Shadow @Nullable protected abstract ChunkHolder getVisibleChunkIfPresent(long chunkPos);

    @Inject(method = "getChunkNow", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ChunkHolder;getChunkIfPresent(Lnet/minecraft/world/level/chunk/status/ChunkStatus;)Lnet/minecraft/world/level/chunk/ChunkAccess;"), cancellable = true)
    private void kilt$bypassFutureChain(int chunkX, int chunkZ, CallbackInfoReturnable<LevelChunk> cir, @Local ChunkHolder chunkHolder) {
        var currentlyLoading = chunkHolder.kilt$getCurrentlyLoading();
        if (currentlyLoading != null) {
            cir.setReturnValue(currentlyLoading);
        }
    }

    // Kilt: A mod that asks for the chunk while it is being loaded would wait for itself. NeoForge asks this after Minecraft's own
    //       cache; mods that make the lookup faster replace all of that, so here it comes first, and costs nothing at other times.
    @Inject(method = "getChunk(IILnet/minecraft/world/level/chunk/status/ChunkStatus;Z)Lnet/minecraft/world/level/chunk/ChunkAccess;", at = @At("HEAD"), cancellable = true)
    private void kilt$getChunkThatIsLoading(int chunkX, int chunkZ, ChunkStatus status, boolean requireChunk, CallbackInfoReturnable<ChunkAccess> cir) {
        if (LoadingChunks.isEmpty() || Thread.currentThread() != this.mainThread)
            return;

        var chunkHolder = this.getVisibleChunkIfPresent(ChunkPos.asLong(chunkX, chunkZ));
        if (chunkHolder != null && chunkHolder.kilt$getCurrentlyLoading() != null) {
            cir.setReturnValue(chunkHolder.kilt$getCurrentlyLoading());
        }
    }

    // Kilt: addRegionTicket and removeRegionTicket handled by Porting Lib
}
