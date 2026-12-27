// TRACKED HASH: 23b22600ecc8455bd8096ea262c743414a793541
// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.client.gui.screens.worldselection;

import java.io.IOException;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.gui.screens.worldselection.WorldOpenFlows;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.WorldStem;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.PrimaryLevelData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WorldOpenFlows.class)
public abstract class WorldOpenFlowsInject {
    // Neo: the mods that a world was saved with are compared with those that are here now
    @Inject(method = "openWorldLoadLevelData", at = @At(value = "INVOKE_ASSIGN", target = "Lnet/minecraft/world/level/storage/LevelStorageSource$LevelStorageAccess;getSummary(Lcom/mojang/serialization/Dynamic;)Lnet/minecraft/world/level/storage/LevelSummary;"))
    private void kilt$readModsOfLevel(LevelStorageSource.LevelStorageAccess level, Runnable onCancel, CallbackInfo ci) throws IOException {
        level.readAdditionalLevelSaveData(false);
    }

    // Neo: the warning about experimental settings comes once for each world
    @WrapOperation(method = "openWorldCheckWorldStemCompatibility", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/worldselection/WorldOpenFlows;askForBackup(Lnet/minecraft/world/level/storage/LevelStorageSource$LevelStorageAccess;ZLjava/lang/Runnable;Ljava/lang/Runnable;)V"))
    private void kilt$askForBackupOnce(WorldOpenFlows instance, LevelStorageSource.LevelStorageAccess level, boolean isCustomized, Runnable load, Runnable onCancel, Operation<Void> original, @Local(argsOnly = true) WorldStem stem) {
        if (!(stem.worldData() instanceof PrimaryLevelData data)) {
            original.call(instance, level, isCustomized, load, onCancel);
        } else if (data.hasConfirmedExperimentalWarning()) {
            load.run();
        } else {
            original.call(instance, level, isCustomized, (Runnable) () -> {
                if (!isCustomized)
                    data.withConfirmedWarning(true);
                load.run();
            }, onCancel);
        }
    }

    @Definition(id = "translatable", method = "Lnet/minecraft/network/chat/Component;translatable(Ljava/lang/String;)Lnet/minecraft/network/chat/MutableComponent;")
    @Expression("translatable('selectWorld.backupWarning.experimental')")
    @ModifyExpressionValue(method = "askForBackup", at = @At("MIXINEXTRAS:EXPRESSION"))
    private MutableComponent kilt$sayThatWarningComesOnce(MutableComponent original) {
        return original.append("\n\n").append(Component.translatable("neoforge.selectWorld.backupWarning.experimental.additional"));
    }
}
