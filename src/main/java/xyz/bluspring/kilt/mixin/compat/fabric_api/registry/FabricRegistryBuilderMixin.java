// Written for Vilt, 28 December 2026.
package xyz.bluspring.kilt.mixin.compat.fabric_api.registry;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.fabricmc.fabric.api.event.registry.FabricRegistryBuilder;
import net.minecraft.core.WritableRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import org.spongepowered.asm.mixin.Mixin;
import xyz.bluspring.kilt.mixin.MappedRegistryAccessor;

/**
 * NeoForge mods can make a registry with Fabric API too, themselves (Thermoo) or through Architectury (TIS-3D). They do it while they are constructed,
 * and by then the registry of registries is closed. The Fabric API that they have on NeoForge opens it for that.
 */
@Mixin(FabricRegistryBuilder.class)
public abstract class FabricRegistryBuilderMixin {
    @WrapMethod(method = "buildAndRegister")
    private WritableRegistry<?> kilt$openRootRegistry(Operation<WritableRegistry<?>> original) {
        var root = (MappedRegistryAccessor) BuiltInRegistries.REGISTRY;

        // Mods are constructed side by side.
        synchronized (root) {
            if (!root.isFrozen())
                return original.call();

            root.setFrozen(false);
            try {
                return original.call();
            } finally {
                BuiltInRegistries.REGISTRY.freeze();
            }
        }
    }
}
