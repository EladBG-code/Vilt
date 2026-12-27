// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injections.locale;

import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.mojang.serialization.JsonOps;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import org.jetbrains.annotations.Nullable;
import xyz.bluspring.kilt.mixin.locale.LanguageAccessor;
import xyz.bluspring.kilt.util.KiltHelper;

import java.io.InputStream;
import java.util.Map;
import java.util.function.BiConsumer;

public interface LanguageInjection {
    /** Where the texts with a format of their own go while Minecraft's version of a method reads the file. */
    ThreadLocal<BiConsumer<String, Component>> kilt$componentOutput = new ThreadLocal<>();

    static void loadFromJson(InputStream stream, BiConsumer<String, String> output, BiConsumer<String, Component> componentOutput) {
        LanguageAccessor.kilt$loadFromJson(stream, output, componentOutput);
    }

    static Component kilt$parseComponent(Map.Entry<String, JsonElement> entry) {
        return ComponentSerialization.CODEC
            .parse(JsonOps.INSTANCE, entry.getValue())
            .getOrThrow(msg -> new JsonParseException("Error parsing translation for " + entry.getKey() + ": " + msg));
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
