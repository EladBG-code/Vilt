// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injections.world.level.block.state;

import java.util.function.Supplier;

import xyz.bluspring.kilt.util.KiltHelper;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;

public interface BlockBehaviourInjection {
    default boolean isAir(BlockState state) {
        throw KiltHelper.createMixinException(BlockBehaviourInjection.class, "isAir");
    }

    interface PropertiesInjection {
        default Supplier<ResourceKey<LootTable>> getLootTableSupplier() {
            throw new IllegalStateException();
        }
        default BlockBehaviour.Properties lootFrom(Supplier<? extends Block> blockIn) {
            throw new IllegalStateException();
        }
        default boolean kilt$hasCopiedDrops() {
            throw new IllegalStateException();
        }
        default void kilt$setHasCopiedDrops(boolean hasCopiedDrops) {
            throw new IllegalStateException();
        }
    }

    interface BlockStateBaseInjection {
        default boolean kilt$isAir() {
            throw KiltHelper.createMixinException(BlockStateBaseInjection.class, "kilt$isAir");
        }

        /** Whether the block or the fluid in it can have an answer of its own to {@code getAdjacentBlockPathType}. */
        default boolean kilt$canHaveAdjacentPathType() {
            throw KiltHelper.createMixinException(BlockStateBaseInjection.class, "kilt$canHaveAdjacentPathType");
        }
    }
}
