// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.mixin.compat.porting_lib;

import io.github.fabricators_of_create.porting_lib.entity.injects.AbstractMinecartInjection;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Porting Lib has NeoForge's method too, but there every rail has the same speed.
 * The priority is higher than Porting Lib's, or its own method would stay.
 */
@Mixin(value = AbstractMinecart.class, priority = 1100)
public abstract class AbstractMinecartMixin extends Entity implements AbstractMinecartInjection {
    protected AbstractMinecartMixin(EntityType<?> entityType, Level level) {
        super(entityType, level);
    }

    @Override
    public void moveMinecartOnRail(BlockPos pos) {
        double share = this.isVehicle() ? 0.75 : 1.0;
        double maxSpeed = ((AbstractMinecart) (Object) this).getMaxSpeedWithRail();
        Vec3 movement = this.getDeltaMovement();

        this.move(MoverType.SELF, new Vec3(
            Mth.clamp(share * movement.x, -maxSpeed, maxSpeed),
            0.0,
            Mth.clamp(share * movement.z, -maxSpeed, maxSpeed)
        ));
    }
}
