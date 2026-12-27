// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.mixin.locale;

import java.io.InputStream;
import java.util.function.BiConsumer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;

@Mixin(Language.class)
public interface LanguageAccessor {
    @Invoker(value = "loadFromJson", remap = false)
    static void kilt$loadFromJson(InputStream stream, BiConsumer<String, String> output, BiConsumer<String, Component> componentOutput) {
        throw new AssertionError();
    }
}
