// TRACKED HASH: 803f79832294bb467746850ed2c5d03a86aa08e3
// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.locale;

import com.google.common.collect.ImmutableMap;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.util.GsonHelper;
import net.neoforged.neoforge.server.LanguageHook;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import xyz.bluspring.kilt.helpers.mixin.CreateStatic;
import xyz.bluspring.kilt.helpers.mixin.GameMethod;
import xyz.bluspring.kilt.injections.locale.LanguageInjection;
import xyz.bluspring.kilt.util.IteratorWrapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.BiConsumer;
import java.util.regex.Pattern;

@Mixin(Language.class)
public abstract class LanguageInject implements LanguageInjection {
    @Shadow @Final private static Logger LOGGER;
    @Shadow @Final private static Gson GSON;
    @Shadow @Final private static Pattern UNSUPPORTED_FORMAT_PATTERN;

    @Shadow
    private static void parseTranslations(BiConsumer<String, String> output, String path) {
    }

    @Shadow
    public static void loadFromJson(InputStream stream, BiConsumer<String, String> output) {
    }

    @WrapOperation(method = "loadDefault", at = @At(value = "INVOKE", target = "Lnet/minecraft/locale/Language;parseTranslations(Ljava/util/function/BiConsumer;Ljava/lang/String;)V"))
    private static void kilt$parseWithComponents(BiConsumer<String, String> output, String path, Operation<Void> original, @Share("components") LocalRef<Map<String, Component>> componentsRef) {
        var components = new HashMap<String, Component>();
        componentsRef.set(components);
        parseTranslations(output, components::put, path);
    }

    @ModifyVariable(method = "loadDefault", at = @At("STORE"))
    private static Map<String, String> kilt$captureLanguageMap(Map<String, String> original, @Share("components") LocalRef<Map<String, Component>> componentsRef) {
        var map = new HashMap<>(original);
        LanguageHook.captureLanguageMap(map, componentsRef.get());

        return map;
    }

    @ModifyReturnValue(method = "loadDefault", at = @At("RETURN"))
    private static Language kilt$giveComponents(Language original, @Share("components") LocalRef<Map<String, Component>> componentsRef) {
        original.kilt$setComponents(componentsRef.get());
        return original;
    }

    private static void parseTranslations(BiConsumer<String, String> output, BiConsumer<String, Component> componentOutput, String path) {
        if (GameMethod.isChanged()) {
            kilt$componentOutput.set(componentOutput);

            try {
                parseTranslations(output, path);
            } finally {
                kilt$componentOutput.remove();
            }

            return;
        }

        try (var stream = Language.class.getResourceAsStream(path)) {
            loadFromJson(stream, output, componentOutput);
        } catch (JsonParseException | IOException e) {
            LOGGER.error("Couldn't read strings from {}", path, e);
        }
    }

    @CreateStatic
    private static void loadFromJson(InputStream stream, BiConsumer<String, String> output, BiConsumer<String, Component> componentOutput) {
        if (GameMethod.isChanged()) {
            kilt$componentOutput.set(componentOutput);

            try {
                loadFromJson(stream, output);
            } finally {
                kilt$componentOutput.remove();
            }

            return;
        }

        var texts = GSON.fromJson(new InputStreamReader(stream, StandardCharsets.UTF_8), JsonObject.class);

        for (var entry : texts.entrySet()) {
            if (entry.getValue().isJsonArray()) {
                var component = LanguageInjection.kilt$parseComponent(entry);
                output.accept(entry.getKey(), component.getString());
                componentOutput.accept(entry.getKey(), component);
            } else {
                output.accept(entry.getKey(), UNSUPPORTED_FORMAT_PATTERN.matcher(GsonHelper.convertToString(entry.getValue(), entry.getKey())).replaceAll("%$1s"));
            }
        }
    }

    @ModifyExpressionValue(method = "loadFromJson(Ljava/io/InputStream;Ljava/util/function/BiConsumer;)V", at = @At(value = "INVOKE", target = "Ljava/util/Set;iterator()Ljava/util/Iterator;"))
    private static <E extends Map.Entry<String, JsonElement>> Iterator<E> kilt$tryParseNeoTranslation(Iterator<E> original, @Local(argsOnly = true) BiConsumer<String, String> output) {
        return new IteratorWrapper<>(original, entry -> {
            if (entry.getValue().isJsonArray()) {
                var component = LanguageInjection.kilt$parseComponent(entry);
                output.accept(entry.getKey(), component.getString());

                if (kilt$componentOutput.get() != null)
                    kilt$componentOutput.get().accept(entry.getKey(), component);

                return null;
            }

            return entry;
        });
    }

    @Override
    public Map<String, String> getLanguageData() {
        return ImmutableMap.of();
    }

    @Override
    public @Nullable Component getComponent(String key) {
        return null;
    }

    @Mixin(targets = "net.minecraft.locale.Language$1")
    public abstract static class AnonymousLanguageInject implements LanguageInjection {
        @Shadow @Final Map<String, String> val$storage;
        @Unique private Map<String, Component> kilt$components = Map.of();

        @Override
        public void kilt$setComponents(Map<String, Component> components) {
            this.kilt$components = components;
        }

        @Override
        public Map<String, String> getLanguageData() {
            return this.val$storage;
        }

        @Override
        public @Nullable Component getComponent(String key) {
            return this.kilt$components.get(key);
        }
    }
}
