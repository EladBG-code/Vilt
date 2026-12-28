// Written for Vilt, 28 December 2026.
package xyz.bluspring.kilt.injections.client.resources.model;

import java.util.function.Predicate;

import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.level.block.state.BlockState;

/** The two models of Minecraft that are put together from others: that of a fence, and that of a block with several looks. */
public interface ModelOfPartsInjection {
    /** Whether the answer is yes for each model that a block in this state can be drawn with. */
    boolean kilt$areAllParts(BlockState state, Predicate<BakedModel> question);
}
