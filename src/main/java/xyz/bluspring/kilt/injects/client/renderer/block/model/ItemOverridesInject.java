// TRACKED HASH: ee2d4b36c902294bee93d8bff904182c9ba84f31
// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.client.renderer.block.model;

import com.google.common.collect.ImmutableList;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.client.renderer.block.model.ItemOverride;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import xyz.bluspring.kilt.helpers.mixin.CreateInitializer;
import xyz.bluspring.kilt.injections.client.renderer.block.model.ItemOverridesInjection;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

@Mixin(ItemOverrides.class)
public abstract class ItemOverridesInject implements ItemOverridesInjection {
    @Shadow @Final @Mutable private ItemOverrides.BakedOverride[] overrides;
    @Shadow @Final @Mutable private ResourceLocation[] properties;

    // Minecraft's own constructor only takes a BlockModel and has no place for the sprite getter,
    // so this one does the same work itself, as NeoForge's does.
    @CreateInitializer
    public ItemOverridesInject(ModelBaker baker, UnbakedModel model, List<ItemOverride> overrides, Function<Material, TextureAtlasSprite> spriteGetter) {
        this.properties = kilt$collectProperties(overrides);

        var propertyIndexes = new Object2IntOpenHashMap<ResourceLocation>();
        for (int i = 0; i < this.properties.length; i++) {
            propertyIndexes.put(this.properties[i], i);
        }

        // The last override in the file wins, so they are kept from last to first.
        var bakedOverrides = new ArrayList<ItemOverrides.BakedOverride>();
        for (int i = overrides.size() - 1; i >= 0; i--) {
            var override = overrides.get(i);
            bakedOverrides.add(new ItemOverrides.BakedOverride(kilt$createMatchers(override, propertyIndexes), this.bakeModel(baker, model, override, spriteGetter)));
        }

        this.overrides = bakedOverrides.toArray(new ItemOverrides.BakedOverride[0]);
    }

    @Unique
    private static ResourceLocation[] kilt$collectProperties(List<ItemOverride> overrides) {
        return overrides.stream()
            .flatMap(ItemOverride::getPredicates)
            .map(ItemOverride.Predicate::getProperty)
            .distinct()
            .toArray(ResourceLocation[]::new);
    }

    @Unique
    private static ItemOverrides.PropertyMatcher[] kilt$createMatchers(ItemOverride override, Object2IntMap<ResourceLocation> propertyIndexes) {
        return override.getPredicates()
            .map(predicate -> new ItemOverrides.PropertyMatcher(propertyIndexes.getInt(predicate.getProperty()), predicate.getValue()))
            .toArray(ItemOverrides.PropertyMatcher[]::new);
    }

    @Nullable
    private BakedModel bakeModel(ModelBaker baker, UnbakedModel model, ItemOverride override, Function<Material, TextureAtlasSprite> spriteGetter) {
        UnbakedModel overrideModel = baker.getModel(override.getModel());
        return Objects.equals(overrideModel, model) ? null : baker.bake(override.getModel(), BlockModelRotation.X0_Y0, spriteGetter);
    }

    @Override
    public ImmutableList<ItemOverrides.BakedOverride> getOverrides() {
        return ImmutableList.copyOf(this.overrides);
    }
}
