// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.compat.fabric.mixin.architectury;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import dev.architectury.registry.registries.fabric.RegistrarManagerImpl;
import net.fabricmc.fabric.api.event.registry.FabricRegistryBuilder;
import net.neoforged.neoforge.registries.BaseMappedRegistry;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import xyz.bluspring.kilt.loader.KiltLoader;

import net.minecraft.core.WritableRegistry;
import net.minecraft.core.registries.BuiltInRegistries;

@IfModLoaded("architectury")
@Pseudo
@Mixin(RegistrarManagerImpl.RegistrarBuilderWrapper.class)
public abstract class RegistrarBuilderWrapperMixin {
    @Shadow @Final
    private String modId;

    // When a NeoForge mod makes a registry of its own, the registry of registries is closed. NeoForge opens it for that as well.
    @WrapOperation(method = "build", at = @At(value = "INVOKE", target = "Lnet/fabricmc/fabric/api/event/registry/FabricRegistryBuilder;buildAndRegister()Lnet/minecraft/core/WritableRegistry;"))
    private WritableRegistry<?> kilt$openRootRegistry(FabricRegistryBuilder<?, ?> builder, Operation<WritableRegistry<?>> original) {
        if (!KiltLoader.Companion.getInstance().hasMod(this.modId))
            return original.call(builder);

        ((BaseMappedRegistry<?>) BuiltInRegistries.REGISTRY).unfreeze();
        try {
            return original.call(builder);
        } finally {
            BuiltInRegistries.REGISTRY.freeze();
        }
    }
}
