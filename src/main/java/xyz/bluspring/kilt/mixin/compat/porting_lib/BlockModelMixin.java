// Written for Vilt, 28 December 2026.
package xyz.bluspring.kilt.mixin.compat.porting_lib;

import io.github.fabricators_of_create.porting_lib.models.geometry.extensions.BlockModelExtension;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.client.renderer.block.model.ItemOverride;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import xyz.bluspring.kilt.mixin.client.renderer.block.model.ItemOverridesAccessor;

import java.util.List;
import java.util.function.Function;

/**
 * Porting Lib has NeoForge's method too, but it leaves out where a mod wants the textures from.
 * The priority is higher than Porting Lib's, or its own method would stay.
 */
@Mixin(value = BlockModel.class, priority = 1100)
public abstract class BlockModelMixin implements BlockModelExtension {
    @Shadow
    @Final
    private List<ItemOverride> overrides;

    @Override
    public ItemOverrides getOverrides(ModelBaker baker, BlockModel blockModel, Function<Material, TextureAtlasSprite> spriteGetter) {
        return this.overrides.isEmpty() ? ItemOverrides.EMPTY : ItemOverridesAccessor.createItemOverrides(baker, blockModel, this.overrides, spriteGetter);
    }
}
