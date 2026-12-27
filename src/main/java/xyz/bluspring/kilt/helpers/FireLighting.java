// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.helpers;

import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.CandleCakeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jetbrains.annotations.Nullable;

/**
 * Flint and steel, fire charges and dispensers light a block by asking it for its lit state in NeoForge. The block of a mod
 * may turn into another block, and any mod may refuse or change the answer. Minecraft only knows its three kinds of blocks.
 */
public final class FireLighting {
    private FireLighting() {}

    /**
     * @param original what Minecraft says about the block
     * @param lit what NeoForge says it turns into, null for nothing
     */
    public static boolean canLight(boolean original, BlockState state, @Nullable BlockState lit) {
        if (lit != null)
            return true;

        // Where Minecraft itself would light it, a mod said no. Otherwise it is a mod that added its own block to Minecraft's check.
        return original && !CampfireBlock.canLight(state) && !CandleBlock.canLight(state) && !CandleCakeBlock.canLight(state);
    }

    /**
     * Whether the state is a mod's own, not the one that Minecraft is about to set.
     */
    public static boolean isOfMod(BlockState state, @Nullable BlockState lit) {
        return lit != null && lit != state.trySetValue(BlockStateProperties.LIT, true);
    }
}
