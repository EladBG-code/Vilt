// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injections.data.registries;

import java.util.List;
import java.util.Map;
import java.util.Set;

import net.neoforged.neoforge.common.conditions.ICondition;
import org.jetbrains.annotations.Nullable;
import xyz.bluspring.kilt.util.KiltHelper;

import net.minecraft.resources.ResourceKey;

public interface RegistriesDatapackGeneratorInjection {
    /**
     * @param modIds only the entries of these mods are written, or all of them when this is null
     * @param conditions what each entry needs to be loaded
     */
    default void kilt$setEntriesToWrite(@Nullable Set<String> modIds, Map<ResourceKey<?>, List<ICondition>> conditions) {
        throw KiltHelper.createMixinException(RegistriesDatapackGeneratorInjection.class, "kilt$setEntriesToWrite");
    }
}
