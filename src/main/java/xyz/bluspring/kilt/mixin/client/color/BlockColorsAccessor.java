// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.mixin.client.color;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.client.color.block.BlockColor;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.core.IdMapper;

@Mixin(BlockColors.class)
public interface BlockColorsAccessor {
    @Accessor("blockColors")
    IdMapper<BlockColor> kilt$getColorsByNumber();
}
