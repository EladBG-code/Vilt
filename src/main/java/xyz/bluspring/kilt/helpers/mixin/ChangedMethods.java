// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.helpers.mixin;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The methods that NeoForge adds to the game, where a mixin of a NeoForge mod changed or replaced them.
 *
 * <p>Vilt asks whether a mod overrides such a method before it calls it in the place of Minecraft's, so that the changes
 * of Fabric mods to Minecraft's method count wherever no mod needs NeoForge's. A mod can also change NeoForge's method
 * itself, and then that has to be called just as well.</p>
 */
public final class ChangedMethods {
    private static final Set<String> METHODS = ConcurrentHashMap.newKeySet();

    private ChangedMethods() {
    }

    static void add(String owner, String name, String desc) {
        METHODS.add(owner + '.' + name + desc);
    }

    public static boolean contains(Class<?> owner, String name, String desc) {
        return METHODS.contains(owner.getName().replace('.', '/') + '.' + name + desc);
    }
}
