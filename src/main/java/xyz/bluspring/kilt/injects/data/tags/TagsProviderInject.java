// TRACKED HASH: 8d47c79d6a772b42135fb88a71db48a51fbae652
// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.data.tags;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.serialization.Codec;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.TagsProvider;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.tags.TagBuilder;
import net.minecraft.tags.TagEntry;
import net.minecraft.tags.TagFile;
import net.minecraft.tags.TagKey;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import net.neoforged.neoforge.common.extensions.ITagAppenderExtension;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.bluspring.kilt.helpers.mixin.CreateInitializer;
import xyz.bluspring.kilt.injections.data.tags.TagsProviderInjection;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

@Mixin(TagsProvider.class)
public abstract class TagsProviderInject<T> implements TagsProviderInjection {
    @Shadow @Final
    protected ResourceKey<? extends Registry<T>> registryKey;
    @Shadow @Final
    protected PackOutput.PathProvider pathProvider;

    protected String modId;
    @Nullable
    protected ExistingFileHelper existingFileHelper;
    private ExistingFileHelper.IResourceType resourceType;
    private ExistingFileHelper.IResourceType elementResourceType;

    protected TagsProviderInject(PackOutput output, ResourceKey<? extends Registry<T>> registryKey, CompletableFuture<HolderLookup.Provider> lookupProvider) {}

    protected TagsProviderInject(PackOutput output, ResourceKey<? extends Registry<T>> registryKey, CompletableFuture<HolderLookup.Provider> lookupProvider, CompletableFuture<TagsProvider.TagLookup<T>> parentProvider) {}

    @CreateInitializer
    protected TagsProviderInject(PackOutput output, ResourceKey<? extends Registry<T>> registryKey, CompletableFuture<HolderLookup.Provider> lookupProvider, String modId, @Nullable ExistingFileHelper existingFileHelper) {
        this(output, registryKey, lookupProvider);
        this.modId = modId;
        this.existingFileHelper = existingFileHelper;
    }

    @CreateInitializer
    protected TagsProviderInject(PackOutput output, ResourceKey<? extends Registry<T>> registryKey, CompletableFuture<HolderLookup.Provider> lookupProvider, CompletableFuture<TagsProvider.TagLookup<T>> parentProvider, String modId, @Nullable ExistingFileHelper existingFileHelper) {
        this(output, registryKey, lookupProvider, parentProvider);
        this.modId = modId;
        this.existingFileHelper = existingFileHelper;
    }

    // Every constructor ends up in this one. A field initialiser would run before the registry key is known.
    @Inject(method = "<init>(Lnet/minecraft/data/PackOutput;Lnet/minecraft/resources/ResourceKey;Ljava/util/concurrent/CompletableFuture;Ljava/util/concurrent/CompletableFuture;)V", at = @At("TAIL"))
    private void kilt$setResourceTypes(PackOutput output, ResourceKey<? extends Registry<T>> registryKey, CompletableFuture<HolderLookup.Provider> lookupProvider, CompletableFuture<TagsProvider.TagLookup<T>> parentProvider, CallbackInfo ci) {
        this.modId = "vanilla";
        this.resourceType = new ExistingFileHelper.ResourceType(PackType.SERVER_DATA, ".json", Registries.tagsDirPath(registryKey));
        this.elementResourceType = new ExistingFileHelper.ResourceType(PackType.SERVER_DATA, ".json", CommonHooks.prefixNamespace(registryKey.location()));
    }

    // Lets a mod choose where a tag is written, or return null to keep it out of the output.
    @Nullable
    protected Path getPath(ResourceLocation id) {
        return this.pathProvider.json(id);
    }

    @ModifyReturnValue(method = "getName", at = @At("RETURN"))
    private String kilt$addModId(String original) {
        return original + " mod id " + this.modId;
    }

    @ModifyExpressionValue(method = "method_27046", at = @At(value = "INVOKE", target = "Ljava/util/stream/Stream;filter(Ljava/util/function/Predicate;)Ljava/util/stream/Stream;"))
    private Stream<TagEntry> kilt$ignoreExistingFiles(Stream<TagEntry> missingReferences) {
        return missingReferences.filter(this::missing);
    }

    @WrapOperation(method = "method_27046", at = @At(value = "INVOKE", target = "Lnet/minecraft/data/PackOutput$PathProvider;json(Lnet/minecraft/resources/ResourceLocation;)Ljava/nio/file/Path;"))
    private Path kilt$useCustomPath(PackOutput.PathProvider instance, ResourceLocation location, Operation<Path> original) {
        return this.getPath(location);
    }

    // This is the last step before writing, so Fabric's own "replace" and "remove" are already in the file.
    @WrapOperation(method = "method_27046", at = @At(value = "INVOKE", target = "Lnet/minecraft/data/DataProvider;saveStable(Lnet/minecraft/data/CachedOutput;Lnet/minecraft/core/HolderLookup$Provider;Lcom/mojang/serialization/Codec;Ljava/lang/Object;Ljava/nio/file/Path;)Ljava/util/concurrent/CompletableFuture;"))
    private CompletableFuture<?> kilt$saveReplaceAndRemove(CachedOutput output, HolderLookup.Provider lookup, Codec<TagFile> codec, Object value, Path path, Operation<CompletableFuture<?>> original, @Local TagBuilder builder) {
        if (path == null)
            return CompletableFuture.completedFuture(null);

        var file = (TagFile) value;
        List<TagEntry> removed = builder.getRemoveEntries().toList();

        if (builder.isReplace() || !removed.isEmpty()) {
            var changed = new TagFile(file.entries(), file.replace() || builder.isReplace());
            changed.kilt$setRemove(Stream.concat(file.remove().stream(), removed.stream()).toList());
            file = changed;
        }

        return original.call(output, lookup, codec, file, path);
    }

    private boolean missing(TagEntry reference) {
        // Optional tags should not be validated
        if (reference.isRequired())
            return this.existingFileHelper == null || !this.existingFileHelper.exists(reference.getId(), reference.isTag() ? this.resourceType : this.elementResourceType);

        return false;
    }

    @ModifyReturnValue(method = "tag", at = @At("RETURN"))
    private TagsProvider.TagAppender<T> kilt$setAppenderModId(TagsProvider.TagAppender<T> original) {
        ((TagAppenderInjection) original).kilt$setModId(this.modId);
        return original;
    }

    @Inject(method = "getOrCreateRawBuilder", at = @At("HEAD"))
    private void kilt$trackGeneratedTag(TagKey<T> tag, CallbackInfoReturnable<TagBuilder> cir) {
        if (this.existingFileHelper != null)
            this.existingFileHelper.trackGenerated(tag.location(), this.resourceType);
    }

    @Override
    public String kilt$getModId() {
        return this.modId;
    }

    @Override
    public void kilt$setExistingFileHelper(ExistingFileHelper fileHelper) {
        this.existingFileHelper = fileHelper;
    }

    @Override
    public void kilt$setModId(String modId) {
        this.modId = modId;
    }

    @Mixin(TagsProvider.TagAppender.class)
    public static class TagAppenderInject<T> implements ITagAppenderExtension<T>, TagAppenderInjection {
        @Shadow @Final private TagBuilder builder;
        private String modId = "<unknown>";

        protected TagAppenderInject(TagBuilder builder) {}

        @CreateInitializer
        protected TagAppenderInject(TagBuilder builder, String modId) {
            this(builder);
            this.modId = modId;
        }

        public TagsProvider.TagAppender<T> add(TagEntry tag) {
            this.builder.add(tag);
            return (TagsProvider.TagAppender<T>) (Object) this;
        }

        public TagBuilder getInternalBuilder() {
            return this.builder;
        }

        public String getModID() {
            return this.modId;
        }

        @Override
        public void kilt$setModId(String modId) {
            this.modId = modId;
        }
    }
}
