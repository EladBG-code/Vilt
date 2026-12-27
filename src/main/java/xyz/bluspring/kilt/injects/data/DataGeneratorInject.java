// TRACKED HASH: de027ad643273d383b040eb1533f1634a1ff65cd
// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.data;

import net.minecraft.WorldVersion;
import net.minecraft.data.DataGenerator;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.bluspring.kilt.injections.data.DataGeneratorInjection;

import java.nio.file.Path;
import java.util.Collections;
import java.util.Map;
import java.util.Set;

@Mixin(DataGenerator.class)
public class DataGeneratorInject implements DataGeneratorInjection {
    @Shadow @Final private Map<String, DataProvider> providersToRun;
    @Shadow @Final private PackOutput vanillaPackOutput;
    @Shadow @Final private Path rootOutputFolder;
    @Shadow @Final private Set<String> allProviderIds;

    private Map<String, DataProvider> providersView;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void kilt$initDataProvidersView(Path rootOutputFolder, WorldVersion version, boolean alwaysGenerate, CallbackInfo ci) {
        this.providersView = Collections.unmodifiableMap(this.providersToRun);
    }

    @Override
    public DataGenerator.PackGenerator getBuiltinDatapack(boolean run, String namespace, String path) {
        var packPath = this.vanillaPackOutput.getOutputFolder(PackOutput.Target.DATA_PACK).resolve(namespace).resolve("datapacks").resolve(path);
        return ((DataGenerator) (Object) this).new PackGenerator(run, namespace + '_' + path, new PackOutput(packPath));
    }

    @Override
    public DataGenerator.PackGenerator getPackGenerator(boolean run, String providerPrefix, String path) {
        return ((DataGenerator) (Object) this).new PackGenerator(run, providerPrefix, this.getPackOutput(path));
    }

    @Override
    public Map<String, DataProvider> getProvidersView() {
        return this.providersView;
    }

    @Override
    public PackOutput getPackOutput() {
        return this.vanillaPackOutput;
    }

    @Override
    public PackOutput getPackOutput(String path) {
        return new PackOutput(this.rootOutputFolder.resolve(path));
    }

    @Override
    public <T extends DataProvider> T addProvider(boolean run, DataProvider.Factory<T> factory) {
        return addProvider(run, factory.create(this.vanillaPackOutput));
    }

    @Override
    public <T extends DataProvider> T addProvider(boolean run, T provider) {
        var id = provider.getName();

        if (!this.allProviderIds.add(id))
            throw new IllegalStateException("Duplicate provider: " + id);

        if (run)
            this.providersToRun.put(id, provider);

        return provider;
    }

    @Override
    public void merge(DataGenerator other) {
        var otherProvidersToRun = ((DataGeneratorInject) (Object) other).providersToRun;

        otherProvidersToRun.forEach((id, provider) -> {
            if (!this.allProviderIds.add(id))
                throw new IllegalStateException("Duplicate provider: " + id);

            this.providersToRun.put(id, provider);
        });

        otherProvidersToRun.clear();
        ((DataGeneratorInject) (Object) other).allProviderIds.clear();
    }
}
