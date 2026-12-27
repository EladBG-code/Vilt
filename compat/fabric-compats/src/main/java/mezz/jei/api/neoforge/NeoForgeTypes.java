// Changed for Vilt, 27 December 2026.
package mezz.jei.api.neoforge;

import mezz.jei.api.fabric.constants.FabricTypes;
import mezz.jei.api.ingredients.IIngredientTypeWithSubtypes;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.Optional;

public final class NeoForgeTypes {

    public static final IIngredientTypeWithSubtypes<Fluid, FluidStack> FLUID_STACK = findFluidStack();

    private NeoForgeTypes() {}

    @SuppressWarnings("unchecked")
    private static IIngredientTypeWithSubtypes<Fluid, FluidStack> findFluidStack() {
        try {
            return (IIngredientTypeWithSubtypes<Fluid, FluidStack>) (Object) FabricTypes.FLUID_STACK;
        } catch (NoClassDefFoundError e) {
            // The only JEI is the one for NeoForge. Its own copy of this class is never reached, because this one is
            // found first, so this has to be the type that JEI for NeoForge would have had.
            return new NeoForgeFluidStack();
        }
    }

    private static final class NeoForgeFluidStack implements IIngredientTypeWithSubtypes<Fluid, FluidStack> {
        private static final int BUCKET = 1000;

        @Override
        public String getUid() {
            return "fluid_stack";
        }

        @Override
        public Class<? extends FluidStack> getIngredientClass() {
            return FluidStack.class;
        }

        @Override
        public Class<? extends Fluid> getIngredientBaseClass() {
            return Fluid.class;
        }

        @Override
        public Fluid getBase(FluidStack ingredient) {
            return ingredient.getFluid();
        }

        @Override
        public FluidStack getDefaultIngredient(Fluid base) {
            return new FluidStack(base, BUCKET);
        }

        // Newer versions of JEI ask for this, the one that Vilt is compiled against does not know it yet.
        public Optional<FluidStack> getRepresentativeIngredient() {
            return Optional.of(new FluidStack(Fluids.WATER, BUCKET));
        }
    }
}
