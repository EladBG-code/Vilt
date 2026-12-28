// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.data.tags;

import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.BannerPatternTagsProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import xyz.bluspring.kilt.helpers.mixin.CreateInitializer;
import xyz.bluspring.kilt.injections.data.tags.TagsProviderInjection;

import java.util.concurrent.CompletableFuture;

@Mixin(BannerPatternTagsProvider.class)
public abstract class BannerPatternTagsProviderInject {
    public BannerPatternTagsProviderInject(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider) {}

    @CreateInitializer
    public BannerPatternTagsProviderInject(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider, String modId, @Nullable ExistingFileHelper existingFileHelper) {
        this(output, lookupProvider);
        ((TagsProviderInjection) this).kilt$addConstructorArgs(modId, existingFileHelper);
    }
}
