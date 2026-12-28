// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.client.renderer.texture.atlas;

import java.util.Collection;
import java.util.Objects;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.platform.NativeImage;
import net.neoforged.neoforge.client.textures.SpriteContentsConstructor;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.bluspring.kilt.helpers.StupidWorkarounds;
import xyz.bluspring.kilt.helpers.mixin.CreateStatic;
import xyz.bluspring.kilt.helpers.mixin.Forwarder;
import xyz.bluspring.kilt.injections.client.renderer.texture.atlas.SpriteResourceLoaderInjection;

import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.atlas.SpriteResourceLoader;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.metadata.MetadataSectionSerializer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceMetadata;

@Mixin(SpriteResourceLoader.class)
public interface SpriteResourceLoaderInject extends SpriteResourceLoaderInjection {
    /**
     * @author NeoForge
     * @reason The loader of a NeoForge mod has only the method with three parameters, so this one needs a body.
     */
    @Nullable
    @Overwrite
    default SpriteContents loadSprite(ResourceLocation id, Resource resource) {
        return this.loadSprite(id, resource, SpriteContents::new);
    }

    // The lambda in create. NeoForge's has the constructor as another parameter.
    @Shadow
    private static @Nullable SpriteContents method_52851(Collection<MetadataSectionSerializer<?>> serializers, ResourceLocation id, Resource resource) {
        throw new AssertionError();
    }

    @CreateStatic
    private static @Nullable SpriteContents lambda$create$0(Collection<MetadataSectionSerializer<?>> serializers, ResourceLocation id, Resource resource, SpriteContentsConstructor constructor) {
        try {
            StupidWorkarounds.kilt$spriteContentsConstructor.set(constructor);
            return method_52851(serializers, id, resource);
        } finally {
            StupidWorkarounds.kilt$spriteContentsConstructor.remove();
        }
    }

    @Forwarder(value = "lambda$create$0", first = true)
    private static @Nullable SpriteContents kilt$forwardCreate(Collection<MetadataSectionSerializer<?>> serializers, ResourceLocation id, Resource resource) {
        return lambda$create$0(serializers, id, resource, kilt$getConstructor());
    }

    @Unique
    private static SpriteContentsConstructor kilt$getConstructor() {
        return Objects.requireNonNullElse(StupidWorkarounds.kilt$spriteContentsConstructor.get(), SpriteContents::new);
    }

    // Kilt TODO: how in the fuck do we do this one?
    @Inject(method = "method_52851", at = @At(value = "NEW", target = "(Lnet/minecraft/resources/ResourceLocation;Lnet/minecraft/client/resources/metadata/animation/FrameSize;Lcom/mojang/blaze3d/platform/NativeImage;Lnet/minecraft/server/packs/resources/ResourceMetadata;)Lnet/minecraft/client/renderer/texture/SpriteContents;"), cancellable = true)
    private static void kilt$useCustomLoadSpriteContents(CallbackInfoReturnable<SpriteContents> cir, @Local(argsOnly = true) ResourceLocation id, @Local FrameSize frameSize, @Local NativeImage image, @Local ResourceMetadata metadata) {
        var constructor = StupidWorkarounds.kilt$spriteContentsConstructor.get();

        if (constructor != null) {
            cir.setReturnValue(constructor.create(id, frameSize, image, metadata));
        }
    }

    @Nullable
    default SpriteContents loadSprite(ResourceLocation id, Resource resource, SpriteContentsConstructor constructor) {
        try {
            StupidWorkarounds.kilt$spriteContentsConstructor.set(constructor);
            return loadSprite(id, resource);
        } finally {
            StupidWorkarounds.kilt$spriteContentsConstructor.set(null);
        }
    }
}
