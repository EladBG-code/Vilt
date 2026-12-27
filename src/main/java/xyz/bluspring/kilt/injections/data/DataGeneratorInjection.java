// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injections.data;

import net.minecraft.data.DataGenerator;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import xyz.bluspring.kilt.processor.FabricInjectedInterface;
import xyz.bluspring.kilt.util.KiltHelper;

import java.util.Map;

@FabricInjectedInterface(DataGenerator.class)
public interface DataGeneratorInjection {
    default Map<String, DataProvider> getProvidersView() {
        throw new IllegalStateException();
    }
    default PackOutput getPackOutput() {
        throw new IllegalStateException();
    }
    default PackOutput getPackOutput(String path) {
        throw new IllegalStateException();
    }
    default DataGenerator.PackGenerator getBuiltinDatapack(boolean run, String namespace, String path) {
        throw KiltHelper.createMixinException(DataGeneratorInjection.class, "getBuiltinDatapack");
    }
    default DataGenerator.PackGenerator getPackGenerator(boolean run, String providerPrefix, String path) {
        throw KiltHelper.createMixinException(DataGeneratorInjection.class, "getPackGenerator");
    }
    default <T extends DataProvider> T addProvider(boolean run, DataProvider.Factory<T> factory) {
        throw new IllegalStateException();
    }
    default <T extends DataProvider> T addProvider(boolean run, T provider) {
        throw new IllegalStateException();
    }
    default void merge(DataGenerator other) {
        throw KiltHelper.createMixinException(DataGeneratorInjection.class, "merge");
    }
}
