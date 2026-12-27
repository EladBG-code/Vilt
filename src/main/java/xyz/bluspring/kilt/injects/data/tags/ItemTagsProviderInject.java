// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.data.tags;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.ItemTagsProvider;
import net.minecraft.data.tags.TagsProvider;
import net.minecraft.tags.TagBuilder;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import xyz.bluspring.kilt.helpers.mixin.CreateInitializer;
import xyz.bluspring.kilt.injections.data.tags.TagsProviderInjection;

import java.util.concurrent.CompletableFuture;

@Mixin(ItemTagsProvider.class)
public abstract class ItemTagsProviderInject {
    public ItemTagsProviderInject(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider, CompletableFuture<TagsProvider.TagLookup<Block>> blockTags) {}

    public ItemTagsProviderInject(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider, CompletableFuture<TagsProvider.TagLookup<Item>> parentProvider, CompletableFuture<TagsProvider.TagLookup<Block>> blockTags) {}

    @CreateInitializer
    public ItemTagsProviderInject(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider, CompletableFuture<TagsProvider.TagLookup<Block>> blockTags, String modId, @Nullable ExistingFileHelper existingFileHelper) {
        this(output, lookupProvider, blockTags);
        ((TagsProviderInjection) this).kilt$addConstructorArgs(modId, existingFileHelper);
    }

    @CreateInitializer
    public ItemTagsProviderInject(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider, CompletableFuture<TagsProvider.TagLookup<Item>> parentProvider, CompletableFuture<TagsProvider.TagLookup<Block>> blockTags, String modId, @Nullable ExistingFileHelper existingFileHelper) {
        this(output, lookupProvider, parentProvider, blockTags);
        ((TagsProviderInjection) this).kilt$addConstructorArgs(modId, existingFileHelper);
    }

    /** The block tag's removed entries are copied along with the ones it adds. */
    @ModifyExpressionValue(method = "method_49650", at = @At(value = "INVOKE", target = "Ljava/util/Optional;orElseThrow(Ljava/util/function/Supplier;)Ljava/lang/Object;"))
    private Object kilt$copyRemovedEntries(Object blockTag, @Local TagBuilder itemTag) {
        ((TagBuilder) blockTag).getRemoveEntries().forEach(itemTag::remove);
        return blockTag;
    }
}
