// Written for Vilt, 28 December 2026.
package xyz.bluspring.kilt.mixin.optimization.block_shapes;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import xyz.bluspring.kilt.injections.world.phys.shapes.VoxelShapeInjection;

import net.minecraft.world.level.block.SupportType;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * What the six sides of a block can carry is worked out for each state of each block, three times until a world is open.
 * It is most of the work that a mod's blocks make then, and nearly all of it is for a shape that was looked at before.
 */
@Mixin(targets = {
    "net.minecraft.world.level.block.SupportType$2", // CENTER
    "net.minecraft.world.level.block.SupportType$3" // RIGID
})
public abstract class SupportTypeMixin {
    @WrapOperation(method = "isSupporting", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/shapes/Shapes;joinIsNotEmpty(Lnet/minecraft/world/phys/shapes/VoxelShape;Lnet/minecraft/world/phys/shapes/VoxelShape;Lnet/minecraft/world/phys/shapes/BooleanOp;)Z"))
    private boolean kilt$askEachShapeOnce(VoxelShape side, VoxelShape support, BooleanOp operation, Operation<Boolean> original) {
        // Something is missing in that side, or else it carries.
        return !((VoxelShapeInjection) side).kilt$isSupporting((SupportType) (Object) this, () -> !original.call(side, support, operation));
    }
}
