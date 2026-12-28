// Written for Vilt, 28 December 2026.
package xyz.bluspring.kilt.injections.client.renderer.block;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.resources.model.BakedModel;

/** What a client remembers of how a block in this state is drawn. */
public interface DrawnBlockStateInjection {
    /** The model with which a block in this state is drawn just as in Minecraft, wherever it stands, or null if there is none. */
    @Nullable BakedModel kilt$getPlainModel();

    void kilt$setPlainModel(@Nullable BakedModel model);
}
