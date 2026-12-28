// Written for Vilt, 28 December 2026.
package xyz.bluspring.kilt.mixin.client.renderer.block.model;

import net.minecraft.client.renderer.block.model.ItemTransform;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ItemTransform.class)
public interface ItemTransformAccessor {
    /** The constructor that {@link xyz.bluspring.kilt.injects.client.renderer.block.model.ItemTransformInject} adds. */
    @Invoker("<init>")
    static ItemTransform createItemTransform(Vector3f rotation, Vector3f translation, Vector3f scale, Vector3f rightRotation) {
        throw new UnsupportedOperationException();
    }
}
