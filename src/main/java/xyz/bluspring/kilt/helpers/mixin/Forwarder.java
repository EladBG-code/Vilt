// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.helpers.mixin;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Tells how Minecraft's version of a method hands on to NeoForge's version, which has more parameters.
 *
 * <p>It stands on a private method of the mixin that adds NeoForge's version. The method has the parameters of
 * Minecraft's version, and all it does is call NeoForge's version with them and with what Vilt knows at that moment for
 * the additional ones. Nobody calls it: {@link MovedMethod} puts its code into Minecraft's version when a mixin of a
 * NeoForge mod aims at NeoForge's.</p>
 *
 * <p>For a constructor the mixin has an empty method {@value MovedMethod#CONSTRUCTOR} with the parameters of NeoForge's
 * constructor, and the marked method calls that one.</p>
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Forwarder {
    /** What Minecraft's version is called in Mojang's names, when NeoForge gave its own another name. */
    String value() default "";

    /**
     * Whether NeoForge's class has NeoForge's version before Minecraft's, or has only that one. A mixin that gives a
     * method's name without its parameters gets the first.
     */
    boolean first() default false;
}
