// TRACKED HASH: 76d201a1a6836dbb6ce5a521f6f40e36bff0dc05
// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.client.renderer.block;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReceiver;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderHandlerRegistry;
import net.neoforged.neoforge.client.textures.FluidSpriteCache;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.bluspring.kilt.helpers.mixin.CreateStatic;

import net.minecraft.client.renderer.block.LiquidBlockRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.HalfTransparentBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

@Mixin(LiquidBlockRenderer.class)
public abstract class LiquidBlockRendererInject {
    @Unique private static final String kilt$SHOULD_RENDER_FACE = "Lnet/minecraft/client/renderer/block/LiquidBlockRenderer;shouldRenderFace(Lnet/minecraft/world/level/BlockAndTintGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/material/FluidState;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/Direction;Lnet/minecraft/world/level/material/FluidState;)Z";

    @Shadow
    private static boolean isFaceOccludedBySelf(BlockGetter level, BlockPos pos, BlockState state, Direction face) {
        throw new UnsupportedOperationException("Implemented via mixin");
    }

    @Inject(method = "setupSprites", at = @At("TAIL"))
    private void kilt$reloadFluidSpriteCache(CallbackInfo ci) {
        FluidSpriteCache.reload();
    }

    @Unique
    private static boolean isNeighborStateHidingOverlay(FluidState selfState, BlockState otherState, Direction neighborFace) {
        return otherState.shouldHideAdjacentFluidFace(neighborFace, selfState);
    }

    // The block beside a fluid may hide the fluid's face, or ask for its overlay. Where it answers as every block of Minecraft does,
    // Minecraft's and Fabric's own way stays, for the mods that change that. An ocean has six of these questions in every block of
    // it, so they only look at Minecraft's answer, and nothing is made for them.
    @ModifyExpressionValue(method = "tesselate", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/block/LiquidBlockRenderer;isNeighborSameFluid(Lnet/minecraft/world/level/material/FluidState;Lnet/minecraft/world/level/material/FluidState;)Z"))
    private boolean kilt$askBlockAbove(boolean isSame, BlockAndTintGetter level, BlockPos pos, VertexConsumer buffer, BlockState selfState, FluidState selfFluid, @Local(ordinal = 2) BlockState above) {
        var hides = isNeighborStateHidingOverlay(selfFluid, above, Direction.DOWN);
        return hides != kilt$isSameFluid(selfFluid, above) ? hides : isSame;
    }

    @Definition(id = "shouldRenderFace", method = kilt$SHOULD_RENDER_FACE)
    @Definition(id = "DOWN", field = "Lnet/minecraft/core/Direction;DOWN:Lnet/minecraft/core/Direction;")
    @Expression("shouldRenderFace(?, ?, ?, ?, DOWN, ?)")
    @ModifyExpressionValue(method = "tesselate", at = @At("MIXINEXTRAS:EXPRESSION"))
    private boolean kilt$askBlockBelow(boolean renders, BlockAndTintGetter level, BlockPos pos, VertexConsumer buffer, BlockState selfState, FluidState selfFluid, @Local(ordinal = 1) BlockState below) {
        return kilt$askBlockBeside(renders, level, pos, selfState, selfFluid, Direction.DOWN, below);
    }

    @Definition(id = "shouldRenderFace", method = kilt$SHOULD_RENDER_FACE)
    @Definition(id = "NORTH", field = "Lnet/minecraft/core/Direction;NORTH:Lnet/minecraft/core/Direction;")
    @Expression("shouldRenderFace(?, ?, ?, ?, NORTH, ?)")
    @ModifyExpressionValue(method = "tesselate", at = @At("MIXINEXTRAS:EXPRESSION"))
    private boolean kilt$askBlockToNorth(boolean renders, BlockAndTintGetter level, BlockPos pos, VertexConsumer buffer, BlockState selfState, FluidState selfFluid, @Local(ordinal = 3) BlockState north) {
        return kilt$askBlockBeside(renders, level, pos, selfState, selfFluid, Direction.NORTH, north);
    }

    @Definition(id = "shouldRenderFace", method = kilt$SHOULD_RENDER_FACE)
    @Definition(id = "SOUTH", field = "Lnet/minecraft/core/Direction;SOUTH:Lnet/minecraft/core/Direction;")
    @Expression("shouldRenderFace(?, ?, ?, ?, SOUTH, ?)")
    @ModifyExpressionValue(method = "tesselate", at = @At("MIXINEXTRAS:EXPRESSION"))
    private boolean kilt$askBlockToSouth(boolean renders, BlockAndTintGetter level, BlockPos pos, VertexConsumer buffer, BlockState selfState, FluidState selfFluid, @Local(ordinal = 4) BlockState south) {
        return kilt$askBlockBeside(renders, level, pos, selfState, selfFluid, Direction.SOUTH, south);
    }

    @Definition(id = "shouldRenderFace", method = kilt$SHOULD_RENDER_FACE)
    @Definition(id = "WEST", field = "Lnet/minecraft/core/Direction;WEST:Lnet/minecraft/core/Direction;")
    @Expression("shouldRenderFace(?, ?, ?, ?, WEST, ?)")
    @ModifyExpressionValue(method = "tesselate", at = @At("MIXINEXTRAS:EXPRESSION"))
    private boolean kilt$askBlockToWest(boolean renders, BlockAndTintGetter level, BlockPos pos, VertexConsumer buffer, BlockState selfState, FluidState selfFluid, @Local(ordinal = 5) BlockState west) {
        return kilt$askBlockBeside(renders, level, pos, selfState, selfFluid, Direction.WEST, west);
    }

    @Definition(id = "shouldRenderFace", method = kilt$SHOULD_RENDER_FACE)
    @Definition(id = "EAST", field = "Lnet/minecraft/core/Direction;EAST:Lnet/minecraft/core/Direction;")
    @Expression("shouldRenderFace(?, ?, ?, ?, EAST, ?)")
    @ModifyExpressionValue(method = "tesselate", at = @At("MIXINEXTRAS:EXPRESSION"))
    private boolean kilt$askBlockToEast(boolean renders, BlockAndTintGetter level, BlockPos pos, VertexConsumer buffer, BlockState selfState, FluidState selfFluid, @Local(ordinal = 6) BlockState east) {
        return kilt$askBlockBeside(renders, level, pos, selfState, selfFluid, Direction.EAST, east);
    }

    @Unique
    private static boolean kilt$askBlockBeside(boolean renders, BlockAndTintGetter level, BlockPos pos, BlockState selfState, FluidState selfFluid, Direction direction, BlockState neighbor) {
        if (isNeighborStateHidingOverlay(selfFluid, neighbor, direction.getOpposite()) != kilt$isSameFluid(selfFluid, neighbor))
            return shouldRenderFace(level, pos, selfFluid, selfState, direction, neighbor);

        return renders;
    }

    @Unique
    private static boolean kilt$isSameFluid(FluidState selfFluid, BlockState neighbor) {
        return neighbor.getFluidState().getType().isSame(selfFluid.getType());
    }

    @ModifyReceiver(method = "tesselate", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;getU(F)F", ordinal = 0), slice = @Slice(from = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;getBlock()Lnet/minecraft/world/level/block/Block;")))
    private TextureAtlasSprite kilt$askBlockForOverlay(TextureAtlasSprite sprite, float u, @Local(argsOnly = true) BlockAndTintGetter level, @Local(argsOnly = true) BlockPos pos, @Local(argsOnly = true) FluidState fluidState,
                                                            @Local(ordinal = 1) BlockPos neighborPos, @Local(ordinal = 0) LocalRef<TextureAtlasSprite> sideSprite) {
        var neighbor = level.getBlockState(neighborPos);
        var showsOverlay = neighbor.shouldDisplayFluidOverlay(level, neighborPos, fluidState);

        if (showsOverlay != (neighbor.getBlock() instanceof HalfTransparentBlock || neighbor.getBlock() instanceof LeavesBlock)) {
            var handler = FluidRenderHandlerRegistry.INSTANCE.get(fluidState.getType());
            var sprites = handler == null ? null : handler.getFluidSprites(level, pos, fluidState);

            if (sprites != null && sprites.length > 2 && sprites[2] != null) {
                sideSprite.set(showsOverlay ? sprites[2] : sprites[1]);
                return sideSprite.get();
            }
        }

        return sprite;
    }

    @CreateStatic
    private static boolean shouldRenderFace(BlockAndTintGetter level, BlockPos pos, FluidState fluidState, BlockState selfState, Direction direction, BlockState otherState) {
        return !isFaceOccludedBySelf(level, pos, selfState, direction) && !isNeighborStateHidingOverlay(fluidState, otherState, direction.getOpposite());
    }

    // Kilt: forge added method
    private void vertex(VertexConsumer pConsumer, float pX, float pY, float pZ, float pRed, float pGreen, float pBlue, float alpha, float pU, float pV, int pPackedLight) {
        pConsumer.addVertex(pX, pY, pZ).setColor(pRed, pGreen, pBlue, alpha).setUv(pU, pV).setLight(pPackedLight).setNormal(0.0F, 1.0F, 0.0F);
    }
}
