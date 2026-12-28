// Written for Vilt, 28 December 2026.
package xyz.bluspring.kilt.compat.transfer.capability

import net.fabricmc.fabric.api.lookup.v1.block.BlockApiLookup
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.state.BlockState
import xyz.bluspring.kilt.Kilt

// What Fabric knows about a block, for a NeoForge mod that asks.
class FabricBlockLookup<S, C>(private val block: Block, private val lookup: BlockApiLookup<S, C>) {
    // Most chests of Fabric's mods have no provider of their own, since Fabric opens every container by itself. NeoForge's
    // mods have to say which of theirs can be opened, so what they don't mention stays closed.
    private val opensByItself = BuiltInRegistries.BLOCK.getKey(block).namespace.let { it != "minecraft" && Kilt.loader.getMod(it) == null }

    fun find(level: Level, pos: BlockPos, state: BlockState, blockEntity: BlockEntity?, context: C?): S? {
        // Asked for every time: a mod of Fabric may name its provider after NeoForge has first asked about the block.
        this.lookup.getProvider(this.block)?.find(level, pos, state, blockEntity, context)?.let { return it }

        if (!this.opensByItself)
            return null

        // The last one that Fabric asks is NeoForge again, which would come back here.
        val question = Question(this.lookup, pos.immutable())
        if (!questions.get().add(question))
            return null

        try {
            return this.lookup.find(level, pos, state, blockEntity, context)
        } finally {
            questions.get().remove(question)
        }
    }

    private data class Question(val lookup: BlockApiLookup<*, *>, val pos: BlockPos)

    companion object {
        private val questions = ThreadLocal.withInitial { mutableSetOf<Question>() }
    }
}
