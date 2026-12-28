// TRACKED HASH: e63986ae2aac1456fe256ecfa6d01712dbfbbc8f
// Changed for Vilt, 28 December 2026.
package xyz.bluspring.kilt.injects.client.resources.model;

import java.util.function.Function;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.extensions.IModelBakerExtension;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

// Vilt: Minecraft's baker and those of NeoForge mods have methods of their own for all of these.
//       What is here is for the bakers of Fabric mods, which know nothing of NeoForge's part.
@Mixin(ModelBaker.class)
public interface ModelBakerInject extends IModelBakerExtension {
    @Shadow @Nullable BakedModel bake(ResourceLocation location, ModelState transform);

    @Override
    @Nullable
    default UnbakedModel getTopLevelModel(ModelResourceLocation location) {
        return null;
    }

    @Override
    @Nullable
    default BakedModel bake(ResourceLocation location, ModelState state, Function<Material, TextureAtlasSprite> sprites) {
        return this.bake(location, state);
    }

    @Override
    @Nullable
    default BakedModel bakeUncached(UnbakedModel model, ModelState state, Function<Material, TextureAtlasSprite> sprites) {
        return model.bake((ModelBaker) this, sprites, state);
    }

    @Override
    default Function<Material, TextureAtlasSprite> getModelTextureGetter() {
        return Material::sprite;
    }
}
