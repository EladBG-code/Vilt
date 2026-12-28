// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.util.client

import net.minecraft.client.renderer.ItemBlockRenderTypes
import net.minecraft.client.resources.model.BakedModel
import net.minecraft.client.resources.model.MultiPartBakedModel
import net.minecraft.client.resources.model.SimpleBakedModel
import net.minecraft.client.resources.model.WeightedBakedModel
import net.minecraft.util.RandomSource
import net.minecraft.world.level.block.LeavesBlock
import net.minecraft.world.level.block.state.BlockState
import net.neoforged.neoforge.client.ChunkRenderTypeSet
import net.neoforged.neoforge.client.extensions.IBakedModelExtension
import net.neoforged.neoforge.client.model.data.ModelData
import xyz.bluspring.kilt.Kilt
import xyz.bluspring.kilt.injections.client.renderer.ItemBlockRenderTypesInjection
import xyz.bluspring.kilt.injections.client.renderer.block.DrawnBlockStateInjection
import xyz.bluspring.kilt.injections.client.resources.model.ModelOfPartsInjection

object KiltClientHelper {
    /**
     * Whether a model has its own answer to which render types it's drawn in, so that it may count on being asked for its
     * quads by render type. Minecraft's own models and Fabric's wrappers have that method too, but only pass the question on.
     */
    private val hasOwnRenderTypes = object : ClassValue<Boolean>() {
        override fun computeValue(type: Class<*>): Boolean {
            return try {
                val owner = type.getMethod("getRenderTypes", BlockState::class.java, RandomSource::class.java, ModelData::class.java).declaringClass
                owner != IBakedModelExtension::class.java && !owner.name.startsWith("net.minecraft.") && !owner.name.startsWith("net.fabricmc.")
            } catch (_: Throwable) {
                false
            }
        }
    }

    /** A fence or a block with several looks may have parts from mods, and what goes for one of those goes for the whole. */
    private fun hasOwnRenderTypes(model: BakedModel, state: BlockState): Boolean {
        return hasOwnRenderTypes.get(model.javaClass)
            || model is ModelOfPartsInjection && !model.`kilt$areAllParts`(state) { !hasOwnRenderTypes(it, state) }
    }

    /**
     * Whether a model leaves everything to its block, and so has the same answers wherever that stands. Only Minecraft's own
     * models are known to do that, and only when their files name no layer.
     */
    private fun leavesAllToBlock(model: BakedModel, state: BlockState): Boolean {
        return when (model.javaClass) {
            SimpleBakedModel::class.java -> !(model as SimpleBakedModel).`kilt$hasBlockRenderTypes`()
            WeightedBakedModel::class.java, MultiPartBakedModel::class.java ->
                (model as ModelOfPartsInjection).`kilt$areAllParts`(state) { leavesAllToBlock(it, state) }
            else -> false
        }
    }

    /** Whether [shouldFallbackToVanilla] said yes before to a block in this state, and would for any other that has no data. */
    @JvmStatic
    fun isKnownAsVanilla(modelData: ModelData?, state: BlockState, model: BakedModel): Boolean {
        return modelData === ModelData.EMPTY && (state as DrawnBlockStateInjection).`kilt$getPlainModel`() === model
    }

    @JvmStatic
    fun shouldFallbackToVanilla(modelData: ModelData?, state: BlockState, renderTypes: ChunkRenderTypeSet, model: BakedModel): Boolean {
        if ((modelData ?: ModelData.EMPTY) == ModelData.EMPTY && renderTypes.`kilt$size`() == 1 && ItemBlockRenderTypesInjection.getRenderLayers(state) == renderTypes) {
            if (renderTypes.first() != ItemBlockRenderTypes.getChunkRenderType(state))
                return false

            // Fun fact: NeoForge mods rely on this behaviour! Let's make sure this is limited to Neo mods only.
            if (state.block is LeavesBlock) {
                val key = state.block.builtInRegistryHolder().key
                if (key != null && Kilt.loader.hasMod(key.location().namespace))
                    return false
            }

            if (!hasOwnRenderTypes(model, state)) {
                if (leavesAllToBlock(model, state))
                    (state as DrawnBlockStateInjection).`kilt$setPlainModel`(model)

                return true
            }
        }

        return false
    }
}
