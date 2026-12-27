// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injections.client.renderer;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import xyz.bluspring.kilt.helpers.FabricImplemented;

import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;

@FabricImplemented(ItemBlockRenderTypes.class)
public interface ItemBlockRenderTypesInjection {
    ChunkRenderTypeSet CUTOUT_MIPPED = ChunkRenderTypeSet.of(RenderType.cutoutMipped());
    ChunkRenderTypeSet SOLID = ChunkRenderTypeSet.of(RenderType.solid());
    /** What NeoForge mods set. Every other block has the one layer that the game or a Fabric mod gave it. */
    Map<Block, ChunkRenderTypeSet> BLOCK_RENDER_TYPES = new ConcurrentHashMap<>();

    static ChunkRenderTypeSet getRenderLayers(BlockState state) {
        throw new AssertionError();
    }

    static void setRenderLayer(Block block, RenderType type) {
        throw new AssertionError();
    }

    static void setRenderLayer(Block block, Predicate<RenderType> predicate) {
        throw new AssertionError();
    }

    static void setRenderLayer(Block block, ChunkRenderTypeSet layers) {
        throw new AssertionError();
    }

    static void setRenderLayer(Fluid fluid, RenderType type) {
        throw new AssertionError();
    }
}
