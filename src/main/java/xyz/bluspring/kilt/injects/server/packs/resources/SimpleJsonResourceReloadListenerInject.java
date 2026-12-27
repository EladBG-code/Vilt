// TRACKED HASH: b77abfa3d010ae58c80d911cff64c39f34dadbd6
// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.server.packs.resources;

import com.google.gson.JsonElement;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import xyz.bluspring.kilt.injections.server.packs.resources.SimpleJsonResourceReloadListenerInjection;
import xyz.bluspring.kilt.workarounds.resource.LoaderConditions;

import java.util.Map;

@Mixin(SimpleJsonResourceReloadListener.class)
public class SimpleJsonResourceReloadListenerInject implements SimpleJsonResourceReloadListenerInjection {
    @Shadow @Final private String directory;

    @ModifyExpressionValue(method = "scanDirectory", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/GsonHelper;fromJson(Lcom/google/gson/Gson;Ljava/io/Reader;Ljava/lang/Class;)Ljava/lang/Object;"))
    private static Object kilt$keepConditionsOfOwnLoader(Object file, @Local Map.Entry<ResourceLocation, Resource> entry) {
        return LoaderConditions.keepOwn((JsonElement) file, entry.getValue().sourcePackId());
    }

    public ResourceLocation getPreparedPath(ResourceLocation rl) {
        return rl.withPath(this.directory + "/" + rl.getPath() + ".json");
    }
}
