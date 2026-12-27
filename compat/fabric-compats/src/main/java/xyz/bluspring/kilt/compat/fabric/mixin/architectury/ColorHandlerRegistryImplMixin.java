// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.compat.fabric.mixin.architectury;

import java.util.function.Supplier;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import dev.architectury.registry.client.rendering.fabric.ColorHandlerRegistryImpl;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import xyz.bluspring.kilt.compat.fabric.architectury.KiltArchitecturyApiCompat;

import net.minecraft.client.color.block.BlockColor;
import net.minecraft.client.color.item.ItemColor;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;

@IfModLoaded("architectury")
@Pseudo
@Mixin(ColorHandlerRegistryImpl.class)
public abstract class ColorHandlerRegistryImplMixin {
    @WrapMethod(method = "registerItemColors")
    private static void kilt$waitForItems(ItemColor itemColor, Supplier<? extends ItemLike>[] items, Operation<Void> original) {
        KiltArchitecturyApiCompat.whenRegistered(RegisterColorHandlersEvent.Item.class, () -> original.call(itemColor, items), items);
    }

    @WrapMethod(method = "registerBlockColors")
    private static void kilt$waitForBlocks(BlockColor blockColor, Supplier<? extends Block>[] blocks, Operation<Void> original) {
        KiltArchitecturyApiCompat.whenRegistered(RegisterColorHandlersEvent.Block.class, () -> original.call(blockColor, blocks), blocks);
    }
}
