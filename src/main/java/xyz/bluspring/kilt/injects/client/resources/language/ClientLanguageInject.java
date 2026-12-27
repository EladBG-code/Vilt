// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.client.resources.language;

import com.google.common.collect.ImmutableMap;
import com.google.common.collect.Maps;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.client.resources.language.ClientLanguage;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.neoforged.fml.i18n.I18nManager;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.bluspring.kilt.helpers.mixin.CreateInitializer;
import xyz.bluspring.kilt.helpers.mixin.CreateStatic;
import xyz.bluspring.kilt.helpers.mixin.Forwarder;
import xyz.bluspring.kilt.helpers.mixin.OpenHandler;
import xyz.bluspring.kilt.injections.locale.LanguageInjection;

import java.io.InputStream;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

@Mixin(ClientLanguage.class)
public abstract class ClientLanguageInject implements LanguageInjection {
    @Shadow @Final private Map<String, String> storage;
    @Shadow private static void appendFrom(String string, List<Resource> list, Map<String, String> map) {}

    @Unique private Map<String, Component> componentStorage = Map.of();

    private ClientLanguageInject(Map<String, String> storage, boolean defaultRightToLeft) {
    }

    @CreateInitializer
    private ClientLanguageInject(Map<String, String> storage, boolean defaultRightToLeft, Map<String, Component> componentStorage) {
        this(storage, defaultRightToLeft);
        this.componentStorage = componentStorage;
    }

    @Unique
    private void kilt$this(Map<String, String> storage, boolean defaultRightToLeft, Map<String, Component> componentStorage) {
    }

    @Forwarder
    private void kilt$forwardConstructor(Map<String, String> storage, boolean defaultRightToLeft) {
        this.kilt$this(storage, defaultRightToLeft, Map.of());
    }

    @Inject(method = "loadFrom", at = @At("HEAD"))
    private static void kilt$initComponentMap(ResourceManager resourceManager, List<String> filenames, boolean defaultRightToLeft, CallbackInfoReturnable<ClientLanguage> cir, @Share("componentMap") LocalRef<Map<String, Component>> componentMap) {
        componentMap.set(Maps.newHashMap());
    }

    @Inject(method = "loadFrom", at = @At(value = "INVOKE", target = "Ljava/lang/String;format(Ljava/util/Locale;Ljava/lang/String;[Ljava/lang/Object;)Ljava/lang/String;", shift = At.Shift.AFTER))
    private static void kilt$loadNeoTranslations(ResourceManager resourceManager, List<String> filenames, boolean defaultRightToLeft, CallbackInfoReturnable<ClientLanguage> cir,
                                                 @Local String language, @Local Map<String, String> storage) {
        storage.putAll(I18nManager.loadTranslations(language));
    }

    @WrapOperation(method = "loadFrom", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/resources/language/ClientLanguage;appendFrom(Ljava/lang/String;Ljava/util/List;Ljava/util/Map;)V"))
    private static void kilt$appendWithComponents(String languageName, List<Resource> resources, Map<String, String> destinationMap, Operation<Void> original, @Share("componentMap") LocalRef<Map<String, Component>> componentMap) {
        if (OpenHandler.isOpen()) {
            appendFrom(languageName, resources, destinationMap, componentMap.get());
            return;
        }

        LanguageInjection.kilt$componentOutput.set(componentMap.get()::put);
        try {
            original.call(languageName, resources, destinationMap);
        } finally {
            LanguageInjection.kilt$componentOutput.remove();
        }
    }

    @WrapOperation(method = "loadFrom", at = @At(value = "NEW", target = "(Ljava/util/Map;Z)Lnet/minecraft/client/resources/language/ClientLanguage;"))
    private static ClientLanguage kilt$addComponents(Map<String, String> storage, boolean defaultRightToLeft, Operation<ClientLanguage> original, @Share("componentMap") LocalRef<Map<String, Component>> componentMap) {
        ClientLanguage language = original.call(storage, defaultRightToLeft);
        language.kilt$setComponents(ImmutableMap.copyOf(componentMap.get()));
        return language;
    }

    @CreateStatic
    private static void appendFrom(String languageName, List<Resource> resources, Map<String, String> destinationMap, Map<String, Component> componentMap) {
        BiConsumer<String, Component> outerOutput = LanguageInjection.kilt$componentOutput.get();
        LanguageInjection.kilt$componentOutput.set(componentMap::put);
        try {
            appendFrom(languageName, resources, destinationMap);
        } finally {
            LanguageInjection.kilt$componentOutput.set(outerOutput);
        }
    }

    @Forwarder
    private static void kilt$forwardAppendFrom(String languageName, List<Resource> resources, Map<String, String> destinationMap) {
        BiConsumer<String, Component> output = LanguageInjection.kilt$getComponentOutput();
        Map<String, Component> components = Maps.newHashMap();
        appendFrom(languageName, resources, destinationMap, components);
        components.forEach(output);
    }

    // Minecraft's version hands on the components as well, so this only is a place for NeoForge's mods.
    @WrapOperation(method = "appendFrom(Ljava/lang/String;Ljava/util/List;Ljava/util/Map;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/locale/Language;loadFromJson(Ljava/io/InputStream;Ljava/util/function/BiConsumer;)V"))
    private static void kilt$loadWithComponents(InputStream stream, BiConsumer<String, String> output, Operation<Void> original) {
        if (OpenHandler.isOpen())
            LanguageInjection.loadFromJson(stream, output, LanguageInjection.kilt$getComponentOutput());
        else
            original.call(stream, output);
    }

    @Override
    public Map<String, String> getLanguageData() {
        return storage;
    }

    @Override
    public @Nullable Component getComponent(String key) {
        return this.componentStorage.get(key);
    }

    @Override
    public void kilt$setComponents(Map<String, Component> components) {
        this.componentStorage = components;
    }
}
