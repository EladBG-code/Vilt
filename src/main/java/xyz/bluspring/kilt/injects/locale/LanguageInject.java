// TRACKED HASH: 803f79832294bb467746850ed2c5d03a86aa08e3
// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.locale;

import com.google.common.collect.ImmutableMap;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.mojang.serialization.JsonOps;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.neoforged.neoforge.server.LanguageHook;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import xyz.bluspring.kilt.helpers.mixin.CreateStatic;
import xyz.bluspring.kilt.helpers.mixin.Forwarder;
import xyz.bluspring.kilt.helpers.mixin.OpenHandler;
import xyz.bluspring.kilt.injections.locale.LanguageInjection;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;

@Mixin(Language.class)
public abstract class LanguageInject implements LanguageInjection {
    @Shadow
    private static void parseTranslations(BiConsumer<String, String> output, String languagePath) {
    }

    @Shadow
    public static void loadFromJson(InputStream stream, BiConsumer<String, String> output) {
    }

    @WrapOperation(method = "loadDefault", at = @At(value = "INVOKE", target = "Lnet/minecraft/locale/Language;parseTranslations(Ljava/util/function/BiConsumer;Ljava/lang/String;)V"))
    private static void kilt$parseWithComponents(BiConsumer<String, String> output, String languagePath, Operation<Void> original, @Share("components") LocalRef<Map<String, Component>> componentsRef) {
        Map<String, Component> components = new HashMap<>();
        componentsRef.set(components);
        if (OpenHandler.isOpen()) {
            parseTranslations(output, components::put, languagePath);
            return;
        }

        LanguageInjection.kilt$componentOutput.set(components::put);
        try {
            original.call(output, languagePath);
        } finally {
            LanguageInjection.kilt$componentOutput.remove();
        }
    }

    @ModifyVariable(method = "loadDefault", at = @At("STORE"))
    private static Map<String, String> kilt$captureLanguageMap(Map<String, String> original, @Share("components") LocalRef<Map<String, Component>> components) {
        var map = new HashMap<>(original);
        LanguageHook.captureLanguageMap(map, components.get());

        return map;
    }

    @ModifyReturnValue(method = "loadDefault", at = @At("RETURN"))
    private static Language kilt$addComponents(Language language, @Share("components") LocalRef<Map<String, Component>> components) {
        language.kilt$setComponents(components.get());
        return language;
    }

    @Unique
    private static void parseTranslations(BiConsumer<String, String> output, BiConsumer<String, Component> componentOutput, String languagePath) {
        BiConsumer<String, Component> outerOutput = LanguageInjection.kilt$componentOutput.get();
        LanguageInjection.kilt$componentOutput.set(componentOutput);
        try {
            parseTranslations(output, languagePath);
        } finally {
            LanguageInjection.kilt$componentOutput.set(outerOutput);
        }
    }

    @Forwarder
    private static void kilt$forwardParseTranslations(BiConsumer<String, String> output, String languagePath) {
        parseTranslations(output, LanguageInjection.kilt$getComponentOutput(), languagePath);
    }

    // Minecraft's version hands on the components as well, so this only is a place for NeoForge's mods.
    @WrapOperation(method = "parseTranslations(Ljava/util/function/BiConsumer;Ljava/lang/String;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/locale/Language;loadFromJson(Ljava/io/InputStream;Ljava/util/function/BiConsumer;)V"))
    private static void kilt$loadWithComponents(InputStream stream, BiConsumer<String, String> output, Operation<Void> original) {
        if (OpenHandler.isOpen())
            loadFromJson(stream, output, LanguageInjection.kilt$getComponentOutput());
        else
            original.call(stream, output);
    }

    @CreateStatic
    private static void loadFromJson(InputStream stream, BiConsumer<String, String> output, BiConsumer<String, Component> componentOutput) {
        BiConsumer<String, Component> outerOutput = LanguageInjection.kilt$componentOutput.get();
        LanguageInjection.kilt$componentOutput.set(componentOutput);
        try {
            loadFromJson(stream, output);
        } finally {
            LanguageInjection.kilt$componentOutput.set(outerOutput);
        }
    }

    @Forwarder
    private static void kilt$forwardLoadFromJson(InputStream stream, BiConsumer<String, String> output) {
        loadFromJson(stream, output, LanguageInjection.kilt$getComponentOutput());
    }

    // Neo: a translation can be a whole text component, written as a list
    @WrapOperation(method = "loadFromJson(Ljava/io/InputStream;Ljava/util/function/BiConsumer;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/GsonHelper;convertToString(Lcom/google/gson/JsonElement;Ljava/lang/String;)Ljava/lang/String;"))
    private static String kilt$readComponent(JsonElement value, String key, Operation<String> original, @Share("component") LocalRef<Component> component) {
        if (!value.isJsonArray()) {
            component.set(null);
            return original.call(value, key);
        }

        component.set(ComponentSerialization.CODEC
            .parse(JsonOps.INSTANCE, value)
            .getOrThrow(msg -> new JsonParseException("Error parsing translation for " + key + ": " + msg)));
        return "";
    }

    @WrapOperation(method = "loadFromJson(Ljava/io/InputStream;Ljava/util/function/BiConsumer;)V", at = @At(value = "INVOKE", target = "Ljava/util/function/BiConsumer;accept(Ljava/lang/Object;Ljava/lang/Object;)V"))
    private static void kilt$acceptComponent(BiConsumer<Object, Object> output, Object key, Object translation, Operation<Void> original, @Share("component") LocalRef<Component> componentRef) {
        Component component = componentRef.get();
        if (component == null) {
            original.call(output, key, translation);
            return;
        }

        original.call(output, key, component.getString());
        LanguageInjection.kilt$getComponentOutput().accept((String) key, component);
    }

    @Mixin(targets = "net.minecraft.locale.Language$1")
    public abstract static class AnonymousLanguageInject implements LanguageInjection {
        @Shadow @Final Map<String, String> val$storage;
        @Unique private Map<String, Component> kilt$components = Map.of();

        @Override
        public Map<String, String> getLanguageData() {
            return this.val$storage;
        }

        @Override
        public @Nullable Component getComponent(String key) {
            return this.kilt$components.get(key);
        }

        @Override
        public void kilt$setComponents(Map<String, Component> components) {
            this.kilt$components = components;
        }
    }

    @Override
    public Map<String, String> getLanguageData() {
        return ImmutableMap.of();
    }

    @Override
    public @Nullable Component getComponent(String key) {
        return null;
    }

    @Override
    public void kilt$setComponents(Map<String, Component> components) {
    }
}
