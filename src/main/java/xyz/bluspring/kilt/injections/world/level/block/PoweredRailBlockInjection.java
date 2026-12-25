// Changed for Vilt, 25 December 2026.
package xyz.bluspring.kilt.injections.world.level.block;

public interface PoweredRailBlockInjection {
    default void registerDefaultState() {
        throw new IllegalStateException();
    }

    default boolean isActivatorRail() {
        throw new IllegalStateException();
    }

    default void kilt$setActivator(boolean value) {
        throw new IllegalStateException();
    }

    /** Whether the rail was made with NeoForge's constructor. A Fabric mod's powered rail can't say that it is one. */
    default boolean kilt$saysWhich() {
        throw new IllegalStateException();
    }
}
