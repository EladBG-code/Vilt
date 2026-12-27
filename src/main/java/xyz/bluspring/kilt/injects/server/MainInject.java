// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.server;

import java.io.IOException;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.server.Main;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.neoforged.neoforge.server.loading.ServerModLoader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Main.class)
public abstract class MainInject {
    @Inject(method = "main", at = @At(value = "INVOKE", target = "Lnet/minecraft/Util;startTimerHackThread()V", shift = At.Shift.AFTER))
    private static void kilt$initForgeLoader(String[] strings, CallbackInfo ci) {
        ServerModLoader.load();
    }

    // Neo: the mods that the world was saved with are compared with those that are here now
    @Inject(method = "main", at = @At(value = "INVOKE_ASSIGN", target = "Lnet/minecraft/world/level/storage/LevelStorageSource$LevelStorageAccess;getSummary(Lcom/mojang/serialization/Dynamic;)Lnet/minecraft/world/level/storage/LevelSummary;", ordinal = 0))
    private static void kilt$readModsOfLevel(String[] strings, CallbackInfo ci, @Local LevelStorageSource.LevelStorageAccess level) throws IOException {
        level.readAdditionalLevelSaveData(false);
    }

    @Inject(method = "main", at = @At(value = "INVOKE_ASSIGN", target = "Lnet/minecraft/world/level/storage/LevelStorageSource$LevelStorageAccess;getSummary(Lcom/mojang/serialization/Dynamic;)Lnet/minecraft/world/level/storage/LevelSummary;", ordinal = 1))
    private static void kilt$readModsOfOldLevel(String[] strings, CallbackInfo ci, @Local LevelStorageSource.LevelStorageAccess level) throws IOException {
        level.readAdditionalLevelSaveData(true);
    }

    // TODO: oh jesus christ good luck.
}
