// TRACKED HASH: 7db9f60a09f2e5b156013ce9fa93086ae63920c1
// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.world.food;

import com.google.common.collect.ImmutableList;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.bluspring.kilt.helpers.mixin.CreateInitializer;
import xyz.bluspring.kilt.injections.world.food.FoodPropertiesBuilderInjection;
import xyz.bluspring.kilt.injections.world.food.FoodPropertiesInjection;
import xyz.bluspring.kilt.injections.world.food.FoodPropertiesPossibleEffectInjection;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

@Mixin(FoodProperties.class)
public abstract class FoodPropertiesInject implements FoodPropertiesInjection {
    @Shadow
    public abstract int nutrition();

    @Shadow
    public abstract float saturation();

    @Shadow
    public abstract boolean canAlwaysEat();

    @Shadow
    public abstract float eatSeconds();

    @Shadow
    public abstract Optional<ItemStack> usingConvertsTo();

    @Shadow
    public abstract List<FoodProperties.PossibleEffect> effects();

    // NeoForge: fixes MC-272643. Two stacks are never equal to Java, so a food that leaves something behind did not equal its own copy.
    @ModifyReturnValue(method = "equals", at = @At("RETURN"))
    private boolean kilt$compareWhatIsLeft(boolean original, Object other) {
        return original || other instanceof FoodProperties food
            && this.nutrition() == food.nutrition()
            && this.saturation() == food.saturation()
            && this.canAlwaysEat() == food.canAlwaysEat()
            && this.eatSeconds() == food.eatSeconds()
            && this.effects().equals(food.effects())
            && this.usingConvertsTo().isPresent() && food.usingConvertsTo().isPresent()
            && ItemStack.matches(this.usingConvertsTo().get(), food.usingConvertsTo().get());
    }

    @Mixin(FoodProperties.PossibleEffect.class)
    public static abstract class PossibleEffectInject implements FoodPropertiesPossibleEffectInjection {
        @Shadow
        @Final
        private MobEffectInstance effect;
        private Supplier<MobEffectInstance> effectSupplier;

        public PossibleEffectInject(MobEffectInstance effect, float probability) {}

        @CreateInitializer
        public PossibleEffectInject(Supplier<MobEffectInstance> effectSupplier, float probability) {
            this((MobEffectInstance) null, probability);
            this.effectSupplier = effectSupplier;
        }

        @Override
        public void kilt$setEffectSupplier(Supplier<MobEffectInstance> effectSupplier) {
            this.effectSupplier = effectSupplier;
        }

        @Inject(method = "<init>", at = @At("TAIL"))
        private void kilt$supplyEffect(MobEffectInstance effect, float probability, CallbackInfo ci) {
            if (effect != null)
                this.effectSupplier = () -> effect;
        }

        @Override
        public Supplier<MobEffectInstance> effectSupplier() {
            return this.effectSupplier;
        }

        @ModifyReturnValue(method = "equals", at = @At("RETURN"))
        private boolean kilt$compareSuppliers(boolean original, Object other) {
            return original && (this.effect != null || Objects.equals(this.effectSupplier, ((FoodProperties.PossibleEffect) other).effectSupplier()));
        }

        @Inject(method = "effect", at = @At("HEAD"), cancellable = true)
        private void changeEffect(CallbackInfoReturnable<MobEffectInstance> cir) {
            if (this.effect == null && this.effectSupplier != null) {
                cir.setReturnValue(new MobEffectInstance(this.effectSupplier.get()));
            }
        }
    }

    @Mixin(FoodProperties.Builder.class)
    public static class BuilderInject implements FoodPropertiesBuilderInjection {

        @Shadow
        @Final
        private ImmutableList.Builder<FoodProperties.PossibleEffect> effects;

        @Override
        public FoodProperties.Builder effect(Supplier<MobEffectInstance> effect, float probability) {
            this.effects.add(FoodPropertiesPossibleEffectInjection.create(effect, probability));
            return (FoodProperties.Builder) (Object) this;
        }
    }

}