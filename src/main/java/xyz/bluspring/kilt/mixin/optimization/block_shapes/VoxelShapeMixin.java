// Written for Vilt, 28 December 2026.
package xyz.bluspring.kilt.mixin.optimization.block_shapes;

import java.util.function.BooleanSupplier;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import xyz.bluspring.kilt.injections.world.phys.shapes.VoxelShapeInjection;

import net.minecraft.world.level.block.SupportType;
import net.minecraft.world.phys.shapes.VoxelShape;

@Mixin(VoxelShape.class)
public abstract class VoxelShapeMixin implements VoxelShapeInjection {
    // Two bits for each kind of support: whether the answer is known, and the answer. They are in one field and written
    // together, so that a thread that comes in between can only make another one ask again.
    @Unique private byte kilt$support;

    @Override
    public boolean kilt$isSupporting(SupportType type, BooleanSupplier answer) {
        int known = 1 << (type.ordinal() * 2);
        int supports = known << 1;
        int support = this.kilt$support;

        if ((support & known) == 0) {
            support |= answer.getAsBoolean() ? known | supports : known;
            this.kilt$support = (byte) support;
        }

        return (support & supports) != 0;
    }
}
