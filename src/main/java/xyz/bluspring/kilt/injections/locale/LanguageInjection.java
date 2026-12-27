// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injections.locale;

import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;
import xyz.bluspring.kilt.util.KiltHelper;

import java.io.InputStream;
import java.util.Map;
import java.util.function.BiConsumer;

public interface LanguageInjection {
    /** What gets the translations that are text components, while Minecraft's methods read a file that may have some. */
    ThreadLocal<@Nullable BiConsumer<String, Component>> kilt$componentOutput = new ThreadLocal<>();

    static BiConsumer<String, Component> kilt$getComponentOutput() {
        BiConsumer<String, Component> output = kilt$componentOutput.get();
        return output == null ? (key, value) -> {} : output;
    }

    static void loadFromJson(InputStream stream, BiConsumer<String, String> output, BiConsumer<String, Component> componentOutput) {
        BiConsumer<String, Component> outerOutput = kilt$componentOutput.get();
        kilt$componentOutput.set(componentOutput);
        try {
            Language.loadFromJson(stream, output);
        } finally {
            kilt$componentOutput.set(outerOutput);
        }
    }

    default Map<String, String> getLanguageData() {
        throw KiltHelper.createMixinException(LanguageInjection.class, "getLanguageData");
    }

    default @Nullable Component getComponent(String key) {
        throw KiltHelper.createMixinException(LanguageInjection.class, "getComponent");
    }

    default void kilt$setComponents(Map<String, Component> components) {
        throw KiltHelper.createMixinException(LanguageInjection.class, "kilt$setComponents");
    }
}
