// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.compat.fabric.mixin.architectury;

import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import dev.architectury.registry.registries.fabric.RegistrarManagerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.bluspring.kilt.compat.fabric.architectury.KiltArchitecturyApiCompat;

@IfModLoaded("architectury")
@Pseudo
@Mixin(RegistrarManagerImpl.RegistryProviderImpl.class)
public abstract class RegistryProviderImplMixin {
    @Inject(method = "<init>", at = @At("TAIL"))
    private void kilt$listenForRegisterEvents(String modId, CallbackInfo ci) {
        KiltArchitecturyApiCompat.listenForRegisterEvents(modId);
    }
}
