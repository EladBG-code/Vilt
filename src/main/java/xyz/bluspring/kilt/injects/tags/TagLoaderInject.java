// Changed for Vilt, 28 December 2026.
package xyz.bluspring.kilt.injects.tags;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.tags.TagEntry;
import net.minecraft.tags.TagLoader;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import xyz.bluspring.kilt.helpers.mixin.CreateInitializer;
import xyz.bluspring.kilt.injections.tags.TagLoaderInjection;

import java.util.List;
import java.util.Map;

// The removing itself is done by Fabric API, for its own "fabric:remove" and for NeoForge's "remove" (TagFileInject): in NeoForge's way, pack
// after pack. An entry that a mod made as one to remove is told to it in TagRemovalInternalsMixin.
@Mixin(TagLoader.class)
public abstract class TagLoaderInject<T> {
    @Shadow @Final private String directory;

    @WrapMethod(method = "load")
    private Map<ResourceLocation, List<TagLoader.EntryWithSource>> kilt$rememberFolder(ResourceManager resourceManager, Operation<Map<ResourceLocation, List<TagLoader.EntryWithSource>>> original) {
        TagLoaderInjection.kilt$folder.set(this.directory);
        try {
            return original.call(resourceManager);
        } finally {
            TagLoaderInjection.kilt$folder.remove();
        }
    }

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
