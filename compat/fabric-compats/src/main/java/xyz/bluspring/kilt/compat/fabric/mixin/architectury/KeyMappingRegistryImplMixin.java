// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.compat.fabric.mixin.architectury;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import dev.architectury.registry.client.keymappings.fabric.KeyMappingRegistryImpl;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;

@IfModLoaded("architectury")
@Pseudo
@Mixin(KeyMappingRegistryImpl.class)
public abstract class KeyMappingRegistryImplMixin {
    // NeoForge mods are loaded when the game has its options already. Their keys are added to those, while Fabric's registry takes no more.
    @WrapMethod(method = "register")
    private static void kilt$registerToOptions(KeyMapping mapping, Operation<Void> original) {
        Options options = Minecraft.getInstance().options;

        if (options != null) {
            new RegisterKeyMappingsEvent(options).register(mapping);
        } else {
            original.call(mapping);
        }
    }
}
