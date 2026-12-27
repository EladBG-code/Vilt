// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.mixin.client.color;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.client.color.item.ItemColor;
import net.minecraft.client.color.item.ItemColors;
import net.minecraft.core.IdMapper;

@Mixin(ItemColors.class)
public interface ItemColorsAccessor {
    @Accessor("itemColors")
    IdMapper<ItemColor> kilt$getColorsByNumber();
}
