// Written for Vilt, 28 December 2026.
package xyz.bluspring.kilt.mixin.workarounds.closing_worlds;

import java.util.Queue;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import org.apache.commons.lang3.mutable.MutableInt;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import net.minecraft.server.level.ChunkMap;

/**
 * A chunk that is still being made can't be unloaded yet, so its task puts itself at the end of the queue again. A server that stops
 * runs the tasks until none is left, but the chunk waits for that same thread, and "Saving worlds" never ended. This is a fault of
 * Minecraft itself, it happens without Vilt too. Each task gets one turn now, and what is left has to wait for the next tick.
 */
@Mixin(ChunkMap.class)
public abstract class ChunkMapMixin {
    // Not required, because there are mods that write the unloading of chunks anew.
    @WrapOperation(method = "processUnloads", at = @At(value = "INVOKE", target = "Ljava/util/Queue;poll()Ljava/lang/Object;"), require = 0)
    private Object kilt$giveEachTaskOneTurn(Queue<Runnable> queue, Operation<Object> original, @Share("turns") LocalRef<MutableInt> turns) {
        if (turns.get() == null)
            turns.set(new MutableInt(queue.size()));

        return turns.get().getAndDecrement() > 0 ? original.call(queue) : null;
    }
}
