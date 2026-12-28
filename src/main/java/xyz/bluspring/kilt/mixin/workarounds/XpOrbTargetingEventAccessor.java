// Written for Vilt, 28 December 2026.
package xyz.bluspring.kilt.mixin.workarounds;

import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.entity.XpOrbTargetingEvent;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Optional;

@Mixin(value = XpOrbTargetingEvent.class, remap = false)
public interface XpOrbTargetingEventAccessor {
    /** Null as long as no mod has named a player, or nobody. */
    @Accessor("followingPlayer")
    @Nullable
    Optional<Player> kilt$isPlayerChosen();
}
