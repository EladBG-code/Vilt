// Written for Vilt, 28 December 2026.
package xyz.bluspring.kilt.mixin.compat.fabric_api.registry;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.fabricmc.fabric.api.command.v2.ArgumentTypeRegistry;
import net.minecraft.commands.synchronization.ArgumentTypeInfo;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModLoadingContext;
import net.neoforged.neoforge.registries.RegisterEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import xyz.bluspring.kilt.mixin.MappedRegistryAccessor;

/**
 * A NeoForge mod that names an argument of its commands to Fabric API does it while it is constructed (Thermoo), when the registry is closed. The Fabric
 * API that it has on NeoForge keeps the argument for the event in which that mod can register things.
 */
@Mixin(ArgumentTypeRegistry.class)
public abstract class ArgumentTypeRegistryMixin {
    @WrapOperation(method = "registerArgumentType", at = @At(value = "INVOKE", target = "Lnet/minecraft/core/Registry;register(Lnet/minecraft/core/Registry;Lnet/minecraft/resources/ResourceLocation;Ljava/lang/Object;)Ljava/lang/Object;"))
    private static Object kilt$waitForRegisterEvent(Registry<?> registry, ResourceLocation id, Object info, Operation<Object> original) {
        IEventBus modBus = ((MappedRegistryAccessor) registry).isFrozen() ? ModLoadingContext.get().getActiveContainer().getEventBus() : null;

        if (modBus == null)
            return original.call(registry, id, info);

        modBus.addListener(RegisterEvent.class, event -> event.register(Registries.COMMAND_ARGUMENT_TYPE, id, () -> (ArgumentTypeInfo<?, ?>) info));
        return info;
    }
}
