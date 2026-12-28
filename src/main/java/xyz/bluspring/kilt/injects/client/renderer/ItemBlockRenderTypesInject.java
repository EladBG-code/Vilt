// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.client.renderer;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

import com.google.common.base.Preconditions;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import xyz.bluspring.kilt.client.KiltClient;
import xyz.bluspring.kilt.helpers.mixin.CreateStatic;
import xyz.bluspring.kilt.injections.client.renderer.ItemBlockRenderTypesInjection;
import xyz.bluspring.kilt.injections.client.renderer.block.DrawnBlockStateInjection;
import xyz.bluspring.kilt.mixin.ItemBlockRenderTypesAccessor;

import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;

import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;

@Mixin(ItemBlockRenderTypes.class)
public abstract class ItemBlockRenderTypesInject implements ItemBlockRenderTypesInjection {
    @CreateStatic private static final ChunkRenderTypeSet CUTOUT_MIPPED = ItemBlockRenderTypesInjection.CUTOUT_MIPPED;
    @CreateStatic private static final ChunkRenderTypeSet SOLID = ItemBlockRenderTypesInjection.SOLID;

    @CreateStatic private static final Map<Block, ChunkRenderTypeSet> BLOCK_RENDER_TYPES = ItemBlockRenderTypesInjection.BLOCK_RENDER_TYPES;
    @Unique private static final Map<RenderType, ChunkRenderTypeSet> kilt$SINGLE_LAYERS = new ConcurrentHashMap<>();

    @CreateStatic
    private static ChunkRenderTypeSet getRenderLayers(BlockState state) {
        if (state.getBlock() instanceof LeavesBlock) {
            return ItemBlockRenderTypesAccessor.isRenderCutout() ? CUTOUT_MIPPED : SOLID;
        }

        var layers = BLOCK_RENDER_TYPES.get(state.getBlock());
        if (layers != null)
            return layers;

        // Kilt: Handle Fabric mods' render types
        return kilt$SINGLE_LAYERS.computeIfAbsent(ItemBlockRenderTypes.getChunkRenderType(state), type -> ChunkRenderTypeSet.of(type));
    }

    @CreateStatic
    private static void setRenderLayer(Block block, RenderType type) {
        kilt$checkIsChunkLayer(type);
        setRenderLayer(block, ChunkRenderTypeSet.of(type));
    }

    @CreateStatic
    private static synchronized void setRenderLayer(Block block, Predicate<RenderType> predicate) {
        setRenderLayer(block, createSetFromPredicate(predicate));
    }

    @CreateStatic
    private static synchronized void setRenderLayer(Block block, ChunkRenderTypeSet layers) {
        checkClientLoading();
        if (!layers.isEmpty())
            BlockRenderLayerMap.INSTANCE.putBlock(block, layers.asList().getFirst());
        BLOCK_RENDER_TYPES.put(block, layers);

        for (BlockState state : block.getStateDefinition().getPossibleStates())
            ((DrawnBlockStateInjection) state).kilt$setPlainModel(null);
    }

    @CreateStatic
    private static synchronized void setRenderLayer(Fluid fluid, RenderType type) {
        kilt$checkIsChunkLayer(type);
        checkClientLoading();
        BlockRenderLayerMap.INSTANCE.putFluid(fluid, type);
    }

    private static ChunkRenderTypeSet createSetFromPredicate(Predicate<RenderType> predicate) {
        return ChunkRenderTypeSet.of(RenderType.chunkBufferLayers().stream().filter(predicate).toArray(RenderType[]::new));
    }

    @Unique
    private static void kilt$checkIsChunkLayer(RenderType type) {
        Preconditions.checkArgument(type.getChunkLayerId() >= 0, "The argument must be a valid chunk render type returned by RenderType#chunkBufferLayers().");
    }

    private static void checkClientLoading() {
        Preconditions.checkState(KiltClient.Companion.getHasInitialized(), "Render layers can only be set during client loading!");
    }
}
