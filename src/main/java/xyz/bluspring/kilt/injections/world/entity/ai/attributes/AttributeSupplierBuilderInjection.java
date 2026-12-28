// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injections.world.entity.ai.attributes;

import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import xyz.bluspring.kilt.mixin.AttributeSupplierAccessor;
import xyz.bluspring.kilt.processor.FabricInjectedInterface;
import xyz.bluspring.kilt.util.KiltHelper;

@FabricInjectedInterface(AttributeSupplier.Builder.class)
public interface AttributeSupplierBuilderInjection {
    static AttributeSupplier.Builder create(AttributeSupplier attributeMap) {
        var builder = new AttributeSupplier.Builder();
        ((AttributeSupplierBuilderInjection) builder).kilt$putAll(((AttributeSupplierAccessor) attributeMap).getInstances());

        return builder;
    }

    default void combine(AttributeSupplier.Builder other) {
        throw KiltHelper.createMixinException(AttributeSupplierBuilderInjection.class, "combine");
    }

    default boolean hasAttribute(Holder<Attribute> attribute) {
        throw KiltHelper.createMixinException(AttributeSupplierBuilderInjection.class, "hasAttribute");
    }

    default Map<Holder<Attribute>, AttributeInstance> kilt$getAll() {
        throw KiltHelper.createMixinException(AttributeSupplierBuilderInjection.class, "kilt$getAll");
    }

    default void kilt$putAll(Map<Holder<Attribute>, AttributeInstance> attributes) {
        throw KiltHelper.createMixinException(AttributeSupplierBuilderInjection.class, "kilt$putAll");
    }
}
