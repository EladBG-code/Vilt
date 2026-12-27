// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.data.loot;

import java.util.stream.Stream;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.loot.EntityLootSubProvider;
import net.minecraft.world.entity.EntityType;

// Vilt: canHaveLootTable, static in the game and not in NeoForge, is changed in DataProviderEarlyRiser.
@Mixin(EntityLootSubProvider.class)
public abstract class EntityLootSubProviderInject {
    protected Stream<EntityType<?>> getKnownEntityTypes() {
        return BuiltInRegistries.ENTITY_TYPE.stream();
    }

    @ModifyExpressionValue(method = "generate(Ljava/util/function/BiConsumer;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/core/DefaultedRegistry;holders()Ljava/util/stream/Stream;"))
    private Stream<Holder.Reference<EntityType<?>>> kilt$useKnownEntityTypes(Stream<Holder.Reference<EntityType<?>>> original) {
        return this.getKnownEntityTypes().map(EntityType::builtInRegistryHolder);
    }
}
