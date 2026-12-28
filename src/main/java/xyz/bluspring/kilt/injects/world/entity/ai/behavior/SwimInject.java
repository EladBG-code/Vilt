// Changed for Vilt, 28 December 2026.
package xyz.bluspring.kilt.injects.world.entity.ai.behavior;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.behavior.Swim;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Swim.class)
public abstract class SwimInject {
    // Breezes ask this too, before they jump.
    @ModifyReturnValue(method = "shouldSwim", at = @At("RETURN"))
    private static boolean kilt$tryCheckFluidType(boolean original, @Local(argsOnly = true) Mob mob) {
        return original || mob.isInFluidType((fluidType, height) -> mob.canSwimInFluidType(fluidType) && height > mob.getFluidJumpThreshold());
    }
}
