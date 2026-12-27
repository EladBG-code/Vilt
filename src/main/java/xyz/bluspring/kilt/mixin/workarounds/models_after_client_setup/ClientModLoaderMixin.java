// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.mixin.workarounds.models_after_client_setup;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.neoforged.neoforge.client.loading.ClientModLoader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import xyz.bluspring.kilt.workarounds.ModelsAfterClientSetup;

import java.util.concurrent.CompletableFuture;

@Mixin(value = ClientModLoader.class, remap = false)
public abstract class ClientModLoaderMixin {
    // The mods' listener is the first in line, so this is known before the models start.
    @ModifyExpressionValue(method = "onResourceReload", at = @At(value = "INVOKE", target = "Ljava/util/concurrent/CompletableFuture;runAsync(Ljava/lang/Runnable;Ljava/util/concurrent/Executor;)Ljava/util/concurrent/CompletableFuture;"))
    private static CompletableFuture<Void> kilt$rememberClientSetup(CompletableFuture<Void> original) {
        return ModelsAfterClientSetup.started(original);
    }
}
