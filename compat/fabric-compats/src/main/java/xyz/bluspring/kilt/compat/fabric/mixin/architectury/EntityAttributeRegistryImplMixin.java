// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.compat.fabric.mixin.architectury;

import java.util.function.Supplier;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import dev.architectury.registry.level.entity.fabric.EntityAttributeRegistryImpl;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import xyz.bluspring.kilt.compat.fabric.architectury.KiltArchitecturyApiCompat;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;

@IfModLoaded("architectury")
@Pseudo
@Mixin(EntityAttributeRegistryImpl.class)
public abstract class EntityAttributeRegistryImplMixin {
    @WrapMethod(method = "register")
    private static void kilt$waitForEntityType(Supplier<? extends EntityType<? extends LivingEntity>> type, Supplier<AttributeSupplier.Builder> attribute, Operation<Void> original) {
        KiltArchitecturyApiCompat.whenRegistered(EntityAttributeCreationEvent.class, () -> original.call(type, attribute), type);
    }
}
