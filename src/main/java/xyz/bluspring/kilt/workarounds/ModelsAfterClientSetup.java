// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.workarounds;

import java.util.concurrent.CompletableFuture;

/**
 * NeoForge mods name the extra models they need in their client setup (Create's add-ons do so for the moving parts of
 * their machines). The setup runs next to the reading of the model files, and NeoForge counts on it being done first.
 * Here every class of a NeoForge mod is changed on its way in, so the setup can be the slower one, and models that are
 * named too late are never loaded. That's why the models are put together only once the setup is over.
 */
public final class ModelsAfterClientSetup {
    private static volatile CompletableFuture<?> clientSetup = CompletableFuture.completedFuture(null);

    private ModelsAfterClientSetup() {}

    public static CompletableFuture<Void> started(CompletableFuture<Void> setup) {
        clientSetup = setup;
        return setup;
    }

    public static <T> CompletableFuture<T> waitFor(CompletableFuture<T> modelFiles) {
        // An error in the setup is told by whoever runs the setup, it must not be told as a broken model as well.
        return modelFiles.thenCombine(clientSetup.handle((result, error) -> null), (files, ignored) -> files);
    }
}
