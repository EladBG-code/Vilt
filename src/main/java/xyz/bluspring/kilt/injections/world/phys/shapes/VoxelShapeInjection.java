// Written for Vilt, 28 December 2026.
package xyz.bluspring.kilt.injections.world.phys.shapes;

import java.util.function.BooleanSupplier;

import net.minecraft.world.level.block.SupportType;

public interface VoxelShapeInjection {
    /** Whether this side of a block carries what needs that support. The first answer is kept, as a shape never changes. */
    boolean kilt$isSupporting(SupportType type, BooleanSupplier answer);
}
