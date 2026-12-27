// Written for Vilt, 25 December 2026.
package xyz.bluspring.kilt.compat.fabric.mixin.jade_forge;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import snownee.jade.api.fluid.JadeFluidObject;
import xyz.bluspring.kilt.helpers.mixin.CreateStatic;

/**
 * NeoForge mods with a Jade plugin call this method, and only the NeoForge build of Jade has it. It is to Jade's fluids what
 * {@link net.neoforged.neoforge.fluids.FluidStack#isSameFluidSameComponents} is to NeoForge's.
 */
@Pseudo
@Mixin(value = JadeFluidObject.class, remap = false)
public abstract class JadeFluidObjectMixin {
    @Unique
    @CreateStatic
    private static boolean isSameFluidSameComponents(JadeFluidObject one, JadeFluidObject other) {
        boolean nothingInEither = one.isEmpty() && other.isEmpty();
        return one.getType() == other.getType() && (nothingInEither || one.getComponents().equals(other.getComponents()));
    }
}
