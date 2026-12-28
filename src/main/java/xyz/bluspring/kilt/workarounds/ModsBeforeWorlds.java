// Written for Vilt, 28 December 2026.
package xyz.bluspring.kilt.workarounds;

import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.loading.ClientModLoader;

/**
 * NeoForge's mods go on loading behind the game's first loading screen, and only when they are done, the game knows the packets that they send. A mod
 * can take that screen away (Remove Reloading Screen), and then a player is in a world or on a server too early: the connection is lost at once.
 * So what leads there waits for the mods.
 */
public final class ModsBeforeWorlds {
    private ModsBeforeWorlds() {}

    public static void waitForMods(Minecraft minecraft) {
        // Loading needs this thread as well, and its tasks are done in here.
        minecraft.managedBlock(() -> !ClientModLoader.isLoading());
    }
}
