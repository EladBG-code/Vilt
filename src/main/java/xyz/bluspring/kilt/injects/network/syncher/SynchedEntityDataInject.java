// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.network.syncher;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializer;
import net.minecraft.network.syncher.SyncedDataHolder;
import net.minecraft.network.syncher.SynchedEntityData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SynchedEntityData.class)
public abstract class SynchedEntityDataInject {
    /**
     * An entity's data is numbered on from that of its parent classes, so a mod that adds data to an entity has to come after the entity itself.
     * On Fabric it does, because Minecraft reads the default attributes of all its entities before the mods start. NeoForge reads them later,
     * so the entity may not have its own numbers yet when the mod asks for one, and its parent class would give out the same number again.
     */
    @Inject(method = "defineId", at = @At("HEAD"))
    private static void kilt$letEntityGoFirst(Class<? extends SyncedDataHolder> clazz, EntityDataSerializer<?> serializer, CallbackInfoReturnable<EntityDataAccessor<?>> cir) throws ClassNotFoundException {
        Class.forName(clazz.getName(), true, clazz.getClassLoader());
    }
}
