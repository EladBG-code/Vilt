// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.compat.fabric.mixin.architectury;

import java.util.function.Supplier;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import dev.architectury.registry.client.level.entity.fabric.EntityModelLayerRegistryImpl;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import xyz.bluspring.kilt.compat.fabric.architectury.KiltArchitecturyApiCompat;

import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.builders.LayerDefinition;

@IfModLoaded("architectury")
@Pseudo
@Mixin(EntityModelLayerRegistryImpl.class)
public abstract class EntityModelLayerRegistryImplMixin {
    // A layer can be registered again on NeoForge, and some mods do that in every RegisterEvent. Fabric's registry stops the game then.
    @WrapMethod(method = "register")
    private static void kilt$registerInEvent(ModelLayerLocation location, Supplier<LayerDefinition> definition, Operation<Void> original) {
        if (!KiltArchitecturyApiCompat.inEventOfNeoForgeMod(EntityRenderersEvent.RegisterLayerDefinitions.class, event -> event.registerLayerDefinition(location, definition))) {
            original.call(location, definition);
        }
    }
}
