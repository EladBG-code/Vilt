// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injections.world.item;

import net.minecraft.world.item.AxeItem;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.registries.datamaps.builtin.NeoForgeDataMaps;

public interface AxeItemInjection {
    static BlockState getAxeStrippingState(BlockState originalState) {
        var strippable = originalState.getBlock().builtInRegistryHolder().getData(NeoForgeDataMaps.STRIPPABLES);

        if (strippable != null)
            return strippable.strippedBlock().withPropertiesOf(originalState);

        var block = AxeItem.STRIPPABLES.get(originalState.getBlock());

        if (block == null)
            return null;

        return block.defaultBlockState().setValue(RotatedPillarBlock.AXIS, originalState.getValue(RotatedPillarBlock.AXIS));
    }
}
