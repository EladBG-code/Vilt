// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.compat.fabric.mixin.architectury;

import java.util.function.Supplier;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import dev.architectury.registry.level.entity.fabric.SpawnPlacementsRegistryImpl;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import xyz.bluspring.kilt.compat.fabric.architectury.KiltArchitecturyApiCompat;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnPlacementType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.levelgen.Heightmap;

@IfModLoaded("architectury")
@Pseudo
@Mixin(SpawnPlacementsRegistryImpl.class)
public abstract class SpawnPlacementsRegistryImplMixin {
    @WrapMethod(method = "register")
    private static <T extends Mob> void kilt$waitForEntityType(Supplier<? extends EntityType<T>> type, SpawnPlacementType spawnPlacement, Heightmap.Types heightmapType, SpawnPlacements.SpawnPredicate<T> spawnPredicate, Operation<Void> original) {
        KiltArchitecturyApiCompat.whenRegistered(RegisterSpawnPlacementsEvent.class, () -> original.call(type, spawnPlacement, heightmapType, spawnPredicate), type);
    }
}
