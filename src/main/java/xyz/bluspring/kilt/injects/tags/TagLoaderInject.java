// Changed for Vilt, 28 December 2026.
package xyz.bluspring.kilt.injects.tags;

import net.minecraft.tags.TagEntry;
import net.minecraft.tags.TagLoader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import xyz.bluspring.kilt.helpers.mixin.CreateInitializer;
import xyz.bluspring.kilt.injections.tags.TagLoaderInjection;

// The removing itself is done by Fabric API, for its own "fabric:remove" and for NeoForge's "remove" (TagFileInject): in NeoForge's way, pack
// after pack. An entry that a mod made as one to remove is told to it in TagRemovalInternalsMixin.
@Mixin(TagLoader.class)
public abstract class TagLoaderInject<T> {
    @Mixin(TagLoader.EntryWithSource.class)
    public abstract static class EntryWithSourceInject implements TagLoaderInjection.EntryWithSourceInjection {
        @Unique private boolean remove = false;

        public EntryWithSourceInject(TagEntry entry, String source) {}

        @CreateInitializer
        public EntryWithSourceInject(TagEntry entry, String source, boolean remove) {
            this(entry, source);
            this.remove = remove;
        }

        @Override
        public boolean remove() {
            return remove;
        }

        @Override
        public void kilt$setRemove(boolean remove) {
            this.remove = remove;
        }
    }
}
