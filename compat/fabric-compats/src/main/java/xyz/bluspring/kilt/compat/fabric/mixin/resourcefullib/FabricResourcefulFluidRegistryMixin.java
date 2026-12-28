// Written for Vilt, 28 December 2026.
package xyz.bluspring.kilt.compat.fabric.mixin.resourcefullib;

import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import com.teamresourceful.resourcefullib.common.fluid.data.FluidData;
import com.teamresourceful.resourcefullib.common.fluid.data.FluidProperties;
import com.teamresourceful.resourcefullib.common.fluid.data.InternalFluidData;
import com.teamresourceful.resourcefullib.common.fluid.neoforge.ResourcefulFluidType;
import com.teamresourceful.resourcefullib.common.fluid.registry.ResourcefulFluidRegistry;
import com.teamresourceful.resourcefullib.common.registry.RegistryEntries;
import com.teamresourceful.resourcefullib.common.registry.RegistryEntry;
import com.teamresourceful.resourcefullib.common.registry.fabric.FabricResourcefulFluidRegistry;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.bluspring.kilt.Kilt;
import xyz.bluspring.kilt.api.compatibility.ModBridgeStrategy;
import xyz.bluspring.kilt.compat.fabric.resourcefullib.KiltResourcefulLibCompat;

import net.minecraft.resources.ResourceLocation;

/** A fluid of a NeoForge mod gets a fluid type, as it does from the NeoForge version of Resourceful Lib. */
@IfModLoaded("resourcefullib")
@Pseudo
@Mixin(value = FabricResourcefulFluidRegistry.class, remap = false)
public abstract class FabricResourcefulFluidRegistryMixin {
    @Shadow @Final private String id;
    @Shadow @Final private RegistryEntries<FluidData> entries;

    @Unique private DeferredRegister<FluidType> kilt$fluidTypes;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void kilt$createFluidTypes(String id, CallbackInfo ci) {
        if (Kilt.Companion.getLoader().hasMod(id) && !ModBridgeStrategy.checkFabricExists(id)) {
            this.kilt$fluidTypes = DeferredRegister.create(NeoForgeRegistries.FLUID_TYPES, id);
            KiltResourcefulLibCompat.attachToModContainer(id, this.kilt$fluidTypes);
        }
    }

    @Inject(method = "register", at = @At("HEAD"), cancellable = true)
    private void kilt$registerFluidType(String name, FluidProperties properties, CallbackInfoReturnable<RegistryEntry<FluidData>> cir) {
        if (this.kilt$fluidTypes != null) {
            var id = ResourceLocation.fromNamespaceAndPath(this.id, name);
            var type = this.kilt$fluidTypes.register(name, () -> new ResourcefulFluidType(id, properties));
            cir.setReturnValue(this.entries.add(new ResourcefulFluidRegistry.Entry(id, new InternalFluidData(id, properties, type))));
        }
    }

    // On Fabric the fluids are there by now, and get their look here. Those of a NeoForge mod come later, and their types know how they look.
    @Inject(method = "init", at = @At("HEAD"), cancellable = true)
    private void kilt$leaveLookToFluidTypes(CallbackInfo ci) {
        if (this.kilt$fluidTypes != null)
            ci.cancel();
    }
}
