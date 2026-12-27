// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.data.tags;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.IntrinsicHolderTagsProvider;
import net.minecraft.data.tags.TagsProvider;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagBuilder;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import net.neoforged.neoforge.common.extensions.IIntrinsicHolderTagAppenderExtension;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import xyz.bluspring.kilt.helpers.mixin.CreateInitializer;
import xyz.bluspring.kilt.injections.data.tags.TagsProviderInjection;

import java.util.concurrent.CompletableFuture;
import java.util.function.Function;

@Mixin(IntrinsicHolderTagsProvider.class)
public abstract class IntrinsicHolderTagsProviderInject<T> {
    public IntrinsicHolderTagsProviderInject(PackOutput output, ResourceKey<? extends Registry<T>> registryKey, CompletableFuture<HolderLookup.Provider> lookupProvider, Function<T, ResourceKey<T>> keyExtractor) {}

    public IntrinsicHolderTagsProviderInject(PackOutput output, ResourceKey<? extends Registry<T>> registryKey, CompletableFuture<HolderLookup.Provider> lookupProvider, CompletableFuture<TagsProvider.TagLookup<T>> parentProvider, Function<T, ResourceKey<T>> keyExtractor) {}

    @CreateInitializer
    public IntrinsicHolderTagsProviderInject(PackOutput output, ResourceKey<? extends Registry<T>> registryKey, CompletableFuture<HolderLookup.Provider> lookupProvider, Function<T, ResourceKey<T>> keyExtractor, String modId, @Nullable ExistingFileHelper existingFileHelper) {
        this(output, registryKey, lookupProvider, keyExtractor);
        ((TagsProviderInjection) this).kilt$addConstructorArgs(modId, existingFileHelper);
    }

    @CreateInitializer
    public IntrinsicHolderTagsProviderInject(PackOutput output, ResourceKey<? extends Registry<T>> registryKey, CompletableFuture<HolderLookup.Provider> lookupProvider, CompletableFuture<TagsProvider.TagLookup<T>> parentProvider, Function<T, ResourceKey<T>> keyExtractor, String modId, @Nullable ExistingFileHelper existingFileHelper) {
        this(output, registryKey, lookupProvider, parentProvider, keyExtractor);
        ((TagsProviderInjection) this).kilt$addConstructorArgs(modId, existingFileHelper);
    }

    @ModifyReturnValue(method = "tag(Lnet/minecraft/tags/TagKey;)Lnet/minecraft/data/tags/IntrinsicHolderTagsProvider$IntrinsicTagAppender;", at = @At("RETURN"))
    private IntrinsicHolderTagsProvider.IntrinsicTagAppender<T> kilt$setAppenderModId(IntrinsicHolderTagsProvider.IntrinsicTagAppender<T> original) {
        ((TagsProviderInjection.TagAppenderInjection) original).kilt$setModId(((TagsProviderInjection) this).kilt$getModId());
        return original;
    }

    @Mixin(IntrinsicHolderTagsProvider.IntrinsicTagAppender.class)
    public abstract static class IntrinsicTagAppenderInject<T> implements IIntrinsicHolderTagAppenderExtension<T> {
        @Shadow @Final private Function<T, ResourceKey<T>> keyExtractor;

        IntrinsicTagAppenderInject(TagBuilder builder, Function<T, ResourceKey<T>> keyExtractor) {}

        @CreateInitializer
        IntrinsicTagAppenderInject(TagBuilder builder, Function<T, ResourceKey<T>> keyExtractor, String modId) {
            this(builder, keyExtractor);
            ((TagsProviderInjection.TagAppenderInjection) this).kilt$setModId(modId);
        }

        @Override
        public ResourceKey<T> getKey(T value) {
            return this.keyExtractor.apply(value);
        }
    }
}
