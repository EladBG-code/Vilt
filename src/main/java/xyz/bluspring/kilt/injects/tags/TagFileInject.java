// Changed for Vilt, 28 December 2026.
package xyz.bluspring.kilt.injects.tags;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import xyz.bluspring.kilt.helpers.mixin.CreateInitializer;
import xyz.bluspring.kilt.injections.tags.TagFileInjection;

import net.minecraft.tags.TagEntry;
import net.minecraft.tags.TagFile;

import net.fabricmc.fabric.api.tag.v1.FabricTagFile;
import net.fabricmc.fabric.impl.tag.TagFileHooks;

@Mixin(TagFile.class)
public abstract class TagFileInject implements TagFileInjection, FabricTagFile, TagFileHooks {
    // Fabric API has the same as "fabric:remove", and does the removing for both. Its codec sets the list anew, so this one is put around it.
    @ModifyExpressionValue(method = "<clinit>", at = @At(value = "INVOKE", target = "Lcom/mojang/serialization/codecs/RecordCodecBuilder;create(Ljava/util/function/Function;)Lcom/mojang/serialization/Codec;"))
    private static Codec<TagFile> kilt$readRemove(Codec<TagFile> original) {
        return RecordCodecBuilder.create(instance -> instance.group(
            MapCodec.assumeMapUnsafe(original).forGetter(Function.identity()),
            TagEntry.CODEC.listOf()
                .optionalFieldOf("remove", List.of())
                .forGetter(TagFileInjection::remove)
        ).apply(instance, (file, remove) -> {
            if (!remove.isEmpty()) {
                var all = new ArrayList<>(file.remove());
                all.addAll(remove);
                file.kilt$setRemove(all);
            }

            return file;
        }));
    }

    // implemented by Fabric API
//    @Unique private List<TagEntry> remove = List.of();
//
//    public List<TagEntry> remove() {
//        return remove;
//    }

    public TagFileInject(List<TagEntry> entries, boolean replace) {}

    @CreateInitializer
    public TagFileInject(List<TagEntry> entries, boolean replace, List<TagEntry> remove) {
        this(entries, replace);
        this.fabric_setRemove(remove);
    }

    @Override
    public void kilt$setRemove(List<TagEntry> remove) {
        this.fabric_setRemove(remove);
    }
}
