// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injections.world.level.levelgen;

import xyz.bluspring.kilt.mixin.DebugLevelSourceAccessor;

public interface DebugLevelSourceInjection {
    static void initValidStates() {
        DebugLevelSourceAccessor.kilt$initValidStates();
    }
}
