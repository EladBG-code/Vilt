// Written for Vilt, 28 December 2026.
package xyz.bluspring.kilt.mixin.compat.fabric_api.tag;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.tags.TagLoader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import xyz.bluspring.kilt.injections.tags.TagLoaderInjection;

import net.fabricmc.fabric.impl.tag.TagRemovalInternals;

@Mixin(TagRemovalInternals.class)
public abstract class TagRemovalInternalsMixin {
    // NeoForge's own entries can say that they remove. A mod puts one in the list of a tag with it.
    @ModifyReturnValue(method = "isEntryRemove", at = @At("RETURN"))
    private static boolean kilt$askEntryItself(boolean original, @Local(argsOnly = true) TagLoader.EntryWithSource entry) {
        return original || ((TagLoaderInjection.EntryWithSourceInjection) (Object) entry).remove();
    }
}
