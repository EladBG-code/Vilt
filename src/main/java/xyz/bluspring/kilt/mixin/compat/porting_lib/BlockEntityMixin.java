// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.mixin.compat.porting_lib;

import io.github.fabricators_of_create.porting_lib.blocks.injects.BlockEntityInjection;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Porting Lib gives block entities the same extra data as NeoForge, in a field of its own.
 * NeoForge mods look for NeoForge's field, so that one holds the data and Porting Lib is sent to it.
 * The priority is higher than Porting Lib's, or its own method would stay.
 */
@Mixin(value = BlockEntity.class, priority = 1100)
public abstract class BlockEntityMixin implements BlockEntityInjection {
    @Override
    public CompoundTag getPortingLibPersistentData() {
        return ((BlockEntity) (Object) this).getPersistentData();
    }

    // Porting Lib has just written the data it read when the block entity was loaded. A mod may have replaced it since.
    @Inject(method = "saveMetadata", at = @At("RETURN"))
    private void kilt$savePersistentData(CompoundTag tag, CallbackInfo ci) {
        var data = ((BlockEntity) (Object) this).kilt$getPersistentDataIfPresent();

        if (data != null)
            tag.put(xyz.bluspring.kilt.injections.world.level.block.entity.BlockEntityInjection.PERSISTENT_DATA_NBT_KEY, data.copy());
        else
            tag.remove(xyz.bluspring.kilt.injections.world.level.block.entity.BlockEntityInjection.PERSISTENT_DATA_NBT_KEY);
    }
}
