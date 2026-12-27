// Changed for Vilt, 28 December 2026.
package xyz.bluspring.kilt.workarounds

import com.mojang.blaze3d.vertex.VertexConsumer
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderHandler
import net.minecraft.client.renderer.texture.TextureAtlasSprite
import net.minecraft.core.BlockPos
import net.minecraft.world.level.BlockAndTintGetter
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.material.FluidState
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions
import net.neoforged.neoforge.client.textures.FluidSpriteCache

class NeoForgeFluidRenderHandler : FluidRenderHandler {
    override fun getFluidSprites(
        view: BlockAndTintGetter?,
        pos: BlockPos?,
        state: FluidState?
    ): Array<TextureAtlasSprite?> {
        return FluidSpriteCache.getFluidSprites(view, pos, state).filterNotNull().toTypedArray()
    }

    override fun getFluidColor(view: BlockAndTintGetter?, pos: BlockPos?, state: FluidState?): Int {
        val extensions = IClientFluidTypeExtensions.of(state)
        if (view == null || pos == null) // Some mods rely on this info really early, but we can't reasonably get the state at that point of time.
            return extensions.tintColor

        return extensions.getTintColor(state, view, pos)
    }

    // Neo: a fluid may draw itself, in place of the way Minecraft draws fluids or on top of it. NeoForge asks in BlockRenderDispatcher,
    // but Sodium never gets there, and it does ask here.
    override fun renderFluid(pos: BlockPos, view: BlockAndTintGetter, consumer: VertexConsumer, blockState: BlockState, state: FluidState) {
        if (!IClientFluidTypeExtensions.of(state).renderFluid(state, view, pos, consumer, blockState))
            super.renderFluid(pos, view, consumer, blockState, state)
    }
}
