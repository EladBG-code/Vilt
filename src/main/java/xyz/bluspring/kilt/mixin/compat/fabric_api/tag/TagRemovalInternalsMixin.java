// Written for Vilt, 28 December 2026.
package xyz.bluspring.kilt.mixin.compat.fabric_api.tag;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagLoader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.bluspring.kilt.injections.tags.TagLoaderInjection;

import net.fabricmc.fabric.impl.tag.TagRemovalInternals;

@Mixin(TagRemovalInternals.class)
public abstract class TagRemovalInternalsMixin {
    // NeoForge's own entries can say that they remove. A mod puts one in the list of a tag with it.
    @ModifyReturnValue(method = "isEntryRemove", at = @At("RETURN"))
    private static boolean kilt$askEntryItself(boolean original, @Local(argsOnly = true) TagLoader.EntryWithSource entry) {
        return original || ((TagLoaderInjection.EntryWithSourceInjection) (Object) entry).remove();
    }

    // Fabric API works out the tag from the name of its file, and for one in a folder it takes the last part alone: "armor" for
    // "enchantable/armor". Nothing was then removed from that tag.
    @Inject(method = "normalizeTagResourceId", at = @At("HEAD"), cancellable = true, require = 0)
    private static void kilt$keepFoldersOfTag(ResourceLocation file, CallbackInfoReturnable<ResourceLocation> cir) {
        var folder = TagLoaderInjection.kilt$folder.get();

        if (folder != null && file.getPath().startsWith(folder + "/"))
            cir.setReturnValue(FileToIdConverter.json(folder).fileToId(file));
    }
}
