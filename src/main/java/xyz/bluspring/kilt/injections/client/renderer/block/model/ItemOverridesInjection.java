// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injections.client.renderer.block.model;

import com.google.common.collect.ImmutableList;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import xyz.bluspring.kilt.processor.FabricInjectedInterface;
import xyz.bluspring.kilt.util.KiltHelper;

@FabricInjectedInterface(ItemOverrides.class)
public interface ItemOverridesInjection {
    default ImmutableList<ItemOverrides.BakedOverride> getOverrides() {
        throw KiltHelper.createMixinException(ItemOverridesInjection.class, "getOverrides");
    }
}
