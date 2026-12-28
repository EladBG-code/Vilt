// Changed for Vilt, 28 December 2026.
package xyz.bluspring.kilt.compat.fabric.mixin.architectury;

import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import dev.architectury.platform.Platform;
import net.neoforged.api.distmarker.Dist;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import xyz.bluspring.kilt.helpers.mixin.CreateStatic;
import xyz.bluspring.kilt.util.DistUtil;

import net.fabricmc.loader.api.FabricLoader;

@IfModLoaded("architectury")
@Pseudo
@Mixin(Platform.class)
public abstract class PlatformMixin {
    // bruh
    @Unique
    @CreateStatic
    private static Dist getEnv() {
        return DistUtil.INSTANCE.envTypeToDist(FabricLoader.getInstance().getEnvironmentType());
    }

    // NeoForge mods ask these: see KiltFabricCompatsInsnConflictRemapProvider.
    @Unique
    @CreateStatic
    private static boolean neoforge$isFabric() {
        return false;
    }

    @Unique
    @CreateStatic
    private static boolean neoforge$isForge() {
        return true;
    }

    @Unique
    @CreateStatic
    private static boolean neoforge$isForgeLike() {
        return true;
    }

    @Unique
    @CreateStatic
    private static boolean neoforge$isNeoForge() {
        return true;
    }
}
