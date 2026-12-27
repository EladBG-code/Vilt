// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.mixin.compat.porting_lib;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.fabricators_of_create.porting_lib.entity.injects.EntityInjection;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Collection;

/**
 * Porting Lib gives entities the same extra data and captured drops as NeoForge, in fields of its own.
 * NeoForge mods look for NeoForge's fields, so those hold the values and Porting Lib is sent to them.
 * The priority is higher than Porting Lib's, or its own methods would stay.
 */
@Mixin(value = Entity.class, priority = 1100)
public abstract class EntityMixin implements EntityInjection {
    @Nullable
    private Collection<ItemEntity> captureDrops = null;

    @Override
    public CompoundTag getCustomData() {
        return ((Entity) (Object) this).getPersistentData();
    }

    @Override
    public @Nullable Collection<ItemEntity> captureDrops() {
        return this.captureDrops;
    }

    @Override
    public @Nullable Collection<ItemEntity> captureDrops(@Nullable Collection<ItemEntity> value) {
        Collection<ItemEntity> previous = this.captureDrops;
        this.captureDrops = value;
        return previous;
    }

    @WrapOperation(method = "spawnAtLocation(Lnet/minecraft/world/item/ItemStack;F)Lnet/minecraft/world/entity/item/ItemEntity;", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean kilt$captureDrop(Level level, Entity entity, Operation<Boolean> original) {
        if (((Entity) (Object) this).captureDrops() != null && entity instanceof ItemEntity item)
            return ((Entity) (Object) this).captureDrops().add(item);

        return original.call(level, entity);
    }
}
