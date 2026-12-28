// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.mixin.workarounds.datamap_fallbacks;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.neoforged.neoforge.registries.BaseMappedRegistry;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.builtin.Compostable;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;

@Mixin(BaseMappedRegistry.class)
public abstract class BaseMappedRegistryMixin<T> implements Registry<T> {
    @ModifyReturnValue(method = "getData", at = @At("RETURN"))
    private <A> A kilt$tryUseFallback(@Nullable A original, @Local(argsOnly = true) DataMapType<T, A> type, @Local(argsOnly = true) ResourceKey<T> key) {
        if (original == null) {
            var value = this.get(key);
            if (value != null) {
                var fallback = type.kilt$getFallbackFor(value);

                // To Fabric, an item that cannot be composted has a chance of 0. Mods take any item with a chance for one that can.
                return fallback instanceof Compostable compostable && compostable.chance() <= 0 ? null : fallback;
            }
        }

        return original;
    }
}
