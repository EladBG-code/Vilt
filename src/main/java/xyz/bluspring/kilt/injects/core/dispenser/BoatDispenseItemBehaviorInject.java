// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.core.dispenser;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.core.dispenser.BoatDispenseItemBehavior;
import net.minecraft.core.dispenser.DefaultDispenseItemBehavior;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.entity.vehicle.ChestBoat;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BoatDispenseItemBehavior.class)
public abstract class BoatDispenseItemBehaviorInject extends DefaultDispenseItemBehavior {
    @Shadow @Final private boolean isChestBoat;

    // Kilt: NeoForge makes the boat before it looks for a place, and asks it whether it floats there. Here one is made just
    //       for the question, so that mods still find the boat that is placed where Minecraft makes it.
    @WrapOperation(method = "execute", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/material/FluidState;is(Lnet/minecraft/tags/TagKey;)Z"))
    private boolean kilt$askBoatAboutFluid(FluidState fluid, TagKey<Fluid> tag, Operation<Boolean> original, @Local ServerLevel level, @Share("boat") LocalRef<Boat> boat) {
        if (fluid.isEmpty())
            return original.call(fluid, tag);

        if (boat.get() == null) {
            boat.set(this.isChestBoat ? new ChestBoat(EntityType.CHEST_BOAT, level) : new Boat(EntityType.BOAT, level));
        }

        return boat.get().canBoatInFluid(fluid);
    }
}
