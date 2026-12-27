// Written for Vilt, 27 December 2026.
package dev.emi.emi.api.neoforge;

import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.config.FluidUnit;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * EMI for Fabric doesn't have this part of EMI's NeoForge API, but NeoForge mods call it.
 */
public final class NeoForgeEmiStack {
    private NeoForgeEmiStack() {}

    public static EmiStack of(FluidStack stack) {
        return EmiStack.of(stack.getFluid(), stack.getComponentsPatch(), toEmiAmount(stack.getAmount()));
    }

    /**
     * NeoForge counts a fluid in millibuckets, and EMI for Fabric in droplets.
     * EMI for NeoForge stays with millibuckets: this class also stands in front of its own one when that EMI is the only one.
     */
    static long toEmiAmount(int millibuckets) {
        return (long) millibuckets * FluidUnit.literDivisor();
    }
}
