// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.helpers;

import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * Counts the chunks that are being loaded right now, so that the lookup of a chunk only has to ask for one of them when
 * there is any. A loaded chunk may load others.
 */
public final class LoadingChunks {
    private static volatile int count;

    private LoadingChunks() {}

    public static boolean isEmpty() {
        return count == 0;
    }

    public static void load(GenerationChunkHolder holder, LevelChunk chunk, Runnable loading) {
        change(1);
        holder.kilt$setCurrentlyLoading(chunk);

        try {
            loading.run();
        } finally {
            holder.kilt$setCurrentlyLoading(null);
            change(-1);
        }
    }

    private static synchronized void change(int by) {
        count += by;
    }
}
