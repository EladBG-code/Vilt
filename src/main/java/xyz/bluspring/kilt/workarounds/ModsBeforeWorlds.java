// Written for Vilt, 28 December 2026.
package xyz.bluspring.kilt.workarounds;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.resources.ReloadInstance;

/**
 * NeoForge's mods go on loading behind the game's first loading screen. Only when they are done, the game knows the packets that they send, and
 * only when that loading is over, they have their textures. A mod can take the screen away (Remove Reloading Screen), and then a player is in a
 * world or on a server too early: the world does not open, or the connection is lost at once. So what leads there waits for that loading.
 */
public final class ModsBeforeWorlds {
    private static ReloadInstance firstLoading;

    private ModsBeforeWorlds() {}

    public static void setFirstLoading(ReloadInstance loading) {
        firstLoading = loading;
    }

    public static boolean isLoading() {
        return firstLoading != null && !firstLoading.isDone();
    }

    public static void waitForMods(Minecraft minecraft) {
        // Loading needs this thread as well: the tasks for the game are done in here, and those for drawing, which else come once a frame.
        minecraft.managedBlock(() -> {
            RenderSystem.replayQueue();
            return !isLoading();
        });
    }
}
