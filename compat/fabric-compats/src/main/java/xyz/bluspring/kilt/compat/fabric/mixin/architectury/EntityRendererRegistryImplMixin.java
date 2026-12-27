// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.compat.fabric.mixin.architectury;

import java.util.function.Supplier;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import dev.architectury.registry.client.level.entity.fabric.EntityRendererRegistryImpl;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import xyz.bluspring.kilt.compat.fabric.architectury.KiltArchitecturyApiCompat;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

@IfModLoaded("architectury")
@Pseudo
@Mixin(EntityRendererRegistryImpl.class)
public abstract class EntityRendererRegistryImplMixin {
    @WrapMethod(method = "register")
    private static <T extends Entity> void kilt$waitForEntityType(Supplier<? extends EntityType<? extends T>> type, EntityRendererProvider<T> provider, Operation<Void> original) {
        KiltArchitecturyApiCompat.whenRegistered(EntityRenderersEvent.RegisterRenderers.class, () -> original.call(type, provider), type);
    }
}
