// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injections.world.entity.animal.horse;

import net.minecraft.world.Container;
import xyz.bluspring.kilt.mixin.AbstractHorseAccessor;

public interface AbstractHorseInjection {
    default Container getInventory() {
        return ((AbstractHorseAccessor) this).getInventory();
    }
}
