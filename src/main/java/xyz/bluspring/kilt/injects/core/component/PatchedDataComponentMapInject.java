// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.core.component;

import com.google.common.math.IntMath;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import it.unimi.dsi.fastutil.objects.Reference2ObjectMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectMaps;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.PatchedDataComponentMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import xyz.bluspring.kilt.injections.core.component.PatchedDataComponentMapInjection;

import java.util.Optional;

@Mixin(PatchedDataComponentMap.class)
public abstract class PatchedDataComponentMapInject implements PatchedDataComponentMapInjection {
    @Shadow private Reference2ObjectMap<DataComponentType<?>, Optional<?>> patch;

    @Override
    public boolean isPatchEmpty() {
        return this.patch.isEmpty();
    }

    // Kilt: In the map's own hash the key and the value of an entry can cancel each other out.
    @WrapOperation(method = "hashCode", at = @At(value = "INVOKE", target = "Lit/unimi/dsi/fastutil/objects/Reference2ObjectMap;hashCode()I"))
    private int kilt$hashPatch(Reference2ObjectMap<DataComponentType<?>, Optional<?>> patch, Operation<Integer> original) {
        return hashPatch(patch);
    }

    @Unique
    private static int hashPatch(Reference2ObjectMap<DataComponentType<?>, Optional<?>> patch) {
        int hash = 0;

        for (var entry : Reference2ObjectMaps.fastIterable(patch)) {
            hash += IntMath.pow(31, System.identityHashCode(entry.getKey()) & 0xFF) * entry.getValue().hashCode();
        }

        return hash;
    }
}
