// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.world.entity.boss;

import net.minecraft.world.entity.boss.EnderDragonPart;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(EnderDragonPart.class)
public abstract class EnderDragonPartInject {
    // Kilt: by all logical means, we should implement this.
    //       however, how the hell do we do that?
    // Vilt: DragonPartEarlyRiser does it, a mixin can't change what a class extends.
}
