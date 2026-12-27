// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.compat.fabric.mixin.emi;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.emi.emi.platform.EmiAgnos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * EMI looks for its Fabric, Forge and NeoForge halves one after the other, and the last one that is found takes over.
 * With EMI for Fabric and EMI for NeoForge both installed that is the NeoForge half, but the game runs the
 * Fabric mod: the NeoForge half finds no plugins, not even EMI's own, and EMI stays without recipes and off the screen.
 */
@Pseudo
@Mixin(value = EmiAgnos.class, remap = false)
public abstract class EmiAgnosMixin {
    @Shadow public static EmiAgnos delegate;

    @WrapOperation(method = "<clinit>", at = @At(value = "INVOKE", target = "Ljava/lang/Class;forName(Ljava/lang/String;)Ljava/lang/Class;"))
    private static Class<?> kilt$emi$keepFirstPlatform(String name, Operation<Class<?>> original) {
        return delegate != null ? delegate.getClass() : original.call(name);
    }
}
