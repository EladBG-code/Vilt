// TRACKED HASH: 39b2eb34331b57077e911b6c5e5ab0553ca207cf
// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.world.entity.ai.attributes;

import com.google.common.collect.ImmutableMap;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.bluspring.kilt.helpers.mixin.CreateInitializer;
import xyz.bluspring.kilt.injections.world.entity.ai.attributes.AttributeSupplierBuilderInjection;
import xyz.bluspring.kilt.mixin.AttributeSupplierAccessor;
import xyz.bluspring.kilt.mixin.AttributeSupplierBuilderAccessor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class AttributeSupplierInject {
    @Mixin(AttributeSupplier.Builder.class)
    public static abstract class BuilderInject implements AttributeSupplierBuilderInjection {
        // NeoForge keeps the attributes in a map, which can be asked and may hold an attribute that is set twice.
        // The game's own builder has the same name in the source, but another one while the game runs. It stays beside the map for the mods that know it.
        private final Map<Holder<Attribute>, AttributeInstance> builder = new HashMap<>();
        private final List<AttributeSupplier.Builder> others = new ArrayList<>();

        public BuilderInject() {}

        @CreateInitializer
        public BuilderInject(AttributeSupplier attributeMap) {
            this();

            this.kilt$putAll(((AttributeSupplierAccessor) attributeMap).getInstances());
        }

        @Override
        public void combine(AttributeSupplier.Builder other) {
            this.kilt$putAll(((AttributeSupplierBuilderInjection) other).kilt$getAll());
            this.others.add(other);
        }

        @Override
        public boolean hasAttribute(Holder<Attribute> attribute) {
            return this.kilt$getAll().containsKey(attribute);
        }

        @Override
        public Map<Holder<Attribute>, AttributeInstance> kilt$getAll() {
            return this.kilt$withMap(((AttributeSupplierBuilderAccessor) this).getBuilder().buildKeepingLast());
        }

        @Override
        public void kilt$putAll(Map<Holder<Attribute>, AttributeInstance> attributes) {
            this.builder.putAll(attributes);
            ((AttributeSupplierBuilderAccessor) this).getBuilder().putAll(attributes);
        }

        @Unique
        private ImmutableMap<Holder<Attribute>, AttributeInstance> kilt$withMap(ImmutableMap<Holder<Attribute>, AttributeInstance> original) {
            return ImmutableMap.<Holder<Attribute>, AttributeInstance>builder().putAll(original).putAll(this.builder).buildKeepingLast();
        }

        @WrapOperation(method = "create", at = @At(value = "INVOKE", target = "Lcom/google/common/collect/ImmutableMap$Builder;put(Ljava/lang/Object;Ljava/lang/Object;)Lcom/google/common/collect/ImmutableMap$Builder;", remap = false))
        private ImmutableMap.Builder<Holder<Attribute>, AttributeInstance> kilt$putInMap(ImmutableMap.Builder<Holder<Attribute>, AttributeInstance> instance, Object attribute, Object value, Operation<ImmutableMap.Builder<Holder<Attribute>, AttributeInstance>> original) {
            this.builder.put((Holder<Attribute>) attribute, (AttributeInstance) value);
            return original.call(instance, attribute, value);
        }

        @ModifyExpressionValue(method = "build", at = @At(value = "INVOKE", target = "Lcom/google/common/collect/ImmutableMap$Builder;buildKeepingLast()Lcom/google/common/collect/ImmutableMap;", remap = false))
        private ImmutableMap<Holder<Attribute>, AttributeInstance> kilt$buildFromMap(ImmutableMap<Holder<Attribute>, AttributeInstance> original) {
            return this.kilt$withMap(original);
        }

        @Inject(at = @At("TAIL"), method = "build")
        public void kilt$build(CallbackInfoReturnable<AttributeSupplier> cir) {
            for (AttributeSupplier.Builder other : others) {
                ((AttributeSupplierBuilderAccessor) other).setInstanceFrozen(true);
            }
        }
    }

}
