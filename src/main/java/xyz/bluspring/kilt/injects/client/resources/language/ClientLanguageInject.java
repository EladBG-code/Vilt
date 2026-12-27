// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.client.resources.language;

import com.google.common.collect.ImmutableMap;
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
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.bluspring.kilt.helpers.mixin.CreateInitializer;
import xyz.bluspring.kilt.helpers.mixin.CreateStatic;
import xyz.bluspring.kilt.helpers.mixin.GameMethod;
import xyz.bluspring.kilt.injections.locale.LanguageInjection;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Mixin(ClientLanguage.class)
public class ClientLanguageInject implements LanguageInjection {
    @Shadow @Final private static Logger LOGGER;
    @Shadow @Final private Map<String, String> storage;

    private Map<String, Component> componentStorage = Map.of();

    private ClientLanguageInject(Map<String, String> storage, boolean defaultRightToLeft) {
    }

    @CreateInitializer
    private ClientLanguageInject(Map<String, String> storage, boolean defaultRightToLeft, Map<String, Component> componentStorage) {
        this(storage, defaultRightToLeft);
        this.componentStorage = componentStorage;
    }

    @Shadow
    private static void appendFrom(String language, List<Resource> resources, Map<String, String> texts) {
    }

    @Inject(method = "loadFrom", at = @At(value = "INVOKE", target = "Ljava/lang/String;format(Ljava/util/Locale;Ljava/lang/String;[Ljava/lang/Object;)Ljava/lang/String;", shift = At.Shift.AFTER))
    private static void kilt$loadNeoTranslations(ResourceManager resourceManager, List<String> filenames, boolean defaultRightToLeft, CallbackInfoReturnable<ClientLanguage> cir,
                                                 @Local String language, @Local Map<String, String> storage) {
        storage.putAll(I18nManager.loadTranslations(language));
    }

    @WrapOperation(method = "loadFrom", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/resources/language/ClientLanguage;appendFrom(Ljava/lang/String;Ljava/util/List;Ljava/util/Map;)V"))
    private static void kilt$appendWithComponents(String language, List<Resource> resources, Map<String, String> texts, Operation<Void> original, @Share("components") LocalRef<Map<String, Component>> componentsRef) {
        if (componentsRef.get() == null)
            componentsRef.set(new HashMap<>());

        appendFrom(language, resources, texts, componentsRef.get());
    }

    @WrapOperation(method = "loadFrom", at = @At(value = "NEW", target = "(Ljava/util/Map;Z)Lnet/minecraft/client/resources/language/ClientLanguage;"))
    private static ClientLanguage kilt$keepComponents(Map<String, String> texts, boolean defaultRightToLeft, Operation<ClientLanguage> original, @Share("components") LocalRef<Map<String, Component>> componentsRef) {
        var components = componentsRef.get() == null ? ImmutableMap.<String, Component>of() : ImmutableMap.copyOf(componentsRef.get());
        return (ClientLanguage) (Object) new ClientLanguageInject(texts, defaultRightToLeft, components);
    }

    @CreateStatic
    private static void appendFrom(String language, List<Resource> resources, Map<String, String> texts, Map<String, Component> components) {
        if (GameMethod.isChanged()) {
            kilt$componentOutput.set(components::put);

            try {
                appendFrom(language, resources, texts);
            } finally {
                kilt$componentOutput.remove();
            }

            return;
        }

        for (Resource resource : resources) {
            try (var stream = resource.open()) {
                LanguageInjection.loadFromJson(stream, texts::put, components::put);
            } catch (IOException e) {
                LOGGER.warn("Failed to load translations for {} from pack {}", language, resource.sourcePackId(), e);
            }
        }
    }

    @Override
    public Map<String, String> getLanguageData() {
        return storage;
    }

    @Override
    public @Nullable Component getComponent(String key) {
        return this.componentStorage.get(key);
    }
}
