// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.helpers;

import java.util.AbstractMap;
import java.util.AbstractSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntFunction;
import java.util.function.ObjIntConsumer;
import java.util.function.ToIntFunction;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;

/**
 * NeoForge goes by the block, the item or the name in some places where the game goes by the number of a registry entry. This is NeoForge's map on
 * top of the game's own store: what is put in one of them is in the other, whoever put it there. A key that the registry doesn't know, such as the
 * name of something in a mod's own registry, is kept in the map alone.
 */
public final class RegistryMap<K, V> extends AbstractMap<K, V> {
    private final Iterable<K> registered;
    private final ToIntFunction<K> toNumber;
    private final IntFunction<@Nullable V> getter;
    private final ObjIntConsumer<@Nullable V> setter;
    private final Map<K, V> others = new HashMap<>();

    private RegistryMap(Iterable<K> registered, ToIntFunction<K> toNumber, IntFunction<@Nullable V> getter, ObjIntConsumer<@Nullable V> setter) {
        this.registered = registered;
        this.toNumber = toNumber;
        this.getter = getter;
        this.setter = setter;
    }

    /** A map by what is registered. The setter gets null for what is taken out. */
    public static <T, V> RegistryMap<T, V> byEntry(Registry<T> registry, IntFunction<@Nullable V> getter, ObjIntConsumer<@Nullable V> setter) {
        return new RegistryMap<>(registry, entry -> registry.getResourceKey(entry).isPresent() ? registry.getId(entry) : -1, getter, setter);
    }

    /** A map by the name that something is registered with. The setter gets null for what is taken out. */
    public static <T, V> RegistryMap<ResourceLocation, V> byName(Registry<T> registry, IntFunction<@Nullable V> getter, ObjIntConsumer<@Nullable V> setter) {
        return new RegistryMap<>(() -> registry.keySet().iterator(), name -> registry.containsKey(name) ? registry.getId(registry.get(name)) : -1, getter, setter);
    }

    @SuppressWarnings("unchecked")
    private int numberOf(@Nullable Object key) {
        return key == null ? -1 : this.toNumber.applyAsInt((K) key);
    }

    @Override
    public @Nullable V get(Object key) {
        int number = this.numberOf(key);
        return number < 0 ? this.others.get(key) : this.getter.apply(number);
    }

    @Override
    public boolean containsKey(Object key) {
        return this.get(key) != null;
    }

    @Override
    public @Nullable V put(K key, V value) {
        int number = this.numberOf(key);
        if (number < 0)
            return this.others.put(key, value);

        V before = this.getter.apply(number);
        this.setter.accept(value, number);
        return before;
    }

    @Override
    public @Nullable V remove(Object key) {
        int number = this.numberOf(key);
        if (number < 0)
            return this.others.remove(key);

        V before = this.getter.apply(number);
        if (before != null)
            this.setter.accept(null, number);

        return before;
    }

    @Override
    public Set<Entry<K, V>> entrySet() {
        return new AbstractSet<>() {
            @Override
            public Iterator<Entry<K, V>> iterator() {
                var keys = RegistryMap.this.keys().iterator();

                return new Iterator<>() {
                    private K last;

                    @Override
                    public boolean hasNext() {
                        return keys.hasNext();
                    }

                    @Override
                    public Entry<K, V> next() {
                        this.last = keys.next();
                        return new StoredEntry(this.last);
                    }

                    @Override
                    public void remove() {
                        RegistryMap.this.remove(this.last);
                    }
                };
            }

            @Override
            public int size() {
                return RegistryMap.this.keys().size();
            }
        };
    }

    private List<K> keys() {
        var keys = new ArrayList<>(this.others.keySet());

        for (K key : this.registered) {
            if (this.containsKey(key))
                keys.add(key);
        }

        return keys;
    }

    private final class StoredEntry extends SimpleEntry<K, V> {
        private StoredEntry(K key) {
            super(key, RegistryMap.this.get(key));
        }

        @Override
        public V setValue(V value) {
            RegistryMap.this.put(this.getKey(), value);
            return super.setValue(value);
        }
    }
}
