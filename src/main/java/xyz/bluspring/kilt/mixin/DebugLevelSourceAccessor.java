// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.mixin;

import net.minecraft.world.level.levelgen.DebugLevelSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(DebugLevelSource.class)
public interface DebugLevelSourceAccessor {
    /** NeoForge's own method in the class, so that the changes of mods to it count. */
    @Invoker(value = "initValidStates", remap = false)
    static void kilt$initValidStates() {
        throw new UnsupportedOperationException();
    }
}
