// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.mixin.client.renderer.block.model;

import net.minecraft.client.renderer.block.model.ItemOverride;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.UnbakedModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.List;
import java.util.function.Function;

@Mixin(ItemOverrides.class)
public interface ItemOverridesAccessor {
    /** The constructor that {@link xyz.bluspring.kilt.injects.client.renderer.block.model.ItemOverridesInject} adds. */
    @Invoker("<init>")
    static ItemOverrides createItemOverrides(ModelBaker baker, UnbakedModel model, List<ItemOverride> overrides, Function<Material, TextureAtlasSprite> spriteGetter) {
        throw new UnsupportedOperationException();
    }
}
