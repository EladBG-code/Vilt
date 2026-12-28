// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injections.world.entity;

import java.util.Stack;

import net.neoforged.neoforge.common.EffectCure;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import xyz.bluspring.kilt.util.KiltHelper;

import net.minecraft.world.entity.player.Player;

public interface LivingEntityInjection {
    default Stack<DamageContainer> kilt$getDamageContainers() {
        throw KiltHelper.createMixinException(LivingEntityInjection.class, "kilt$getDamageContainers");
    }

    /**
     * The container of the current hit. NeoForge works with it alone, the game with a number that it hands from step to step. A mod for
     * Fabric may have changed that number since the last step, so the container follows it first.
     */
    default DamageContainer kilt$containerWith(float damage) {
        DamageContainer container = this.kilt$getDamageContainers().peek();

        if (damage != container.getNewDamage())
            container.setNewDamage(damage);

        return container;
    }

    default float kilt$getOwnMagicDamage() {
        throw KiltHelper.createMixinException(LivingEntityInjection.class, "kilt$getOwnMagicDamage");
    }

    /** What getDamageAfterMagicAbsorb itself leaves of the current hit, before a mod changes the answer. */
    default void kilt$setOwnMagicDamage(float damage) {
        throw KiltHelper.createMixinException(LivingEntityInjection.class, "kilt$setOwnMagicDamage");
    }

    /**
     * Effects and enchantments tell the container themselves what they take away, and NeoForge looks at nothing else. The answer of the method
     * counts only when it is not its own any more: a mod for Fabric has changed it, or the entity of a mod has its own version of the method.
     */
    default void kilt$followMagicDamage(float left) {
        if (left != this.kilt$getOwnMagicDamage())
            this.kilt$getDamageContainers().peek().setNewDamage(left);
    }

    default boolean removeEffectsCuredBy(EffectCure cure) {
        throw KiltHelper.createMixinException(LivingEntityInjection.class, "removeEffectsCuredBy");
    }

    default boolean shouldRiderFaceForward(Player player) {
        throw KiltHelper.createMixinException(LivingEntityInjection.class, "shouldRiderFaceForward");
    }

    default boolean kilt$wasDeathHandledByUs() {
        throw KiltHelper.createMixinException(LivingEntityInjection.class, "kilt$wasDeathHandledByUs");
    }
}
