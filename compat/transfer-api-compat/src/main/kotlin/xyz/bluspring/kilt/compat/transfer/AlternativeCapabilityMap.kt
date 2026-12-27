// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.compat.transfer

import com.google.common.collect.ForwardingMap
import java.util.concurrent.ConcurrentHashMap

class AlternativeCapabilityMap<K : Any, V : Any>(original: Map<K, V>, val provider: (K) -> V) : ForwardingMap<K, V>() {
    // Unlike NeoForge's own map this one still grows in the middle of the game, and both the client and the server ask it.
    private val delegate = ConcurrentHashMap(original)

    override fun delegate(): MutableMap<K, V> = this.delegate

    override fun get(key: K?): V? {
        if (key == null)
            return null

        return this.delegate.computeIfAbsent(key, this.provider)
    }
}
