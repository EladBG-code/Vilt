// Written for Vilt, 28 December 2026.
package xyz.bluspring.kilt.helpers;

import java.util.Map;
import java.util.Objects;

/**
 * NeoForge asks a data map where Minecraft asks a map of its own. Data packs and the mods of NeoForge speak through the data map,
 * and a Fabric mod through the game's. So the data map counts, except where the game's map is no longer as the game has filled it.
 */
public final class VanillaMap<K, V> {
    private final Map<K, V> map;
    private final Map<K, V> byGame;

    /** To be made right after the game has filled its map. */
    public VanillaMap(Map<K, V> map) {
        this.map = map;
        this.byGame = Map.copyOf(map);
    }

    /** Whether a mod has given the key another value than the game, or none. */
    public boolean isChanged(K key) {
        return !Objects.equals(this.map.get(key), this.byGame.get(key));
    }
}
