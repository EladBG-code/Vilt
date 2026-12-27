// TRACKED HASH: 1f339cc07d3074a4bb35df3381caf49d3b2c9d20
// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.world.level.block.entity;

import com.mojang.datafixers.util.Either;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.neoforged.neoforge.common.extensions.IOwnedSpawner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SpawnerBlockEntity.class)
public abstract class SpawnerBlockEntityInject {
    @Mixin(targets = "net.minecraft.world.level.block.entity.SpawnerBlockEntity$1")
    public static abstract class BaseSpawnerInject implements IOwnedSpawner {
        @Unique private SpawnerBlockEntity kilt$owner;

        // Minecraft's class does not keep the spawner it belongs to.
        @Inject(method = "<init>", at = @At("TAIL"))
        private void kilt$rememberOwner(SpawnerBlockEntity owner, CallbackInfo ci) {
            this.kilt$owner = owner;
        }

        @Override
        public Either<BlockEntity, Entity> getOwner() {
            return Either.left(this.kilt$owner);
        }
    }
}
