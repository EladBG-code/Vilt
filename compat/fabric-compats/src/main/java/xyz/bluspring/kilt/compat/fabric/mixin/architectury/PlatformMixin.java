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

    // Which loader runs? A NeoForge mod asks here, see KiltFabricCompatsInsnConflictRemapProvider. With the answer "Fabric"
    // it would look for classes that only its file for Fabric has, as Roughly Enough Items does.

    @Unique
    @CreateStatic
    private static boolean neoforge$isFabric() {
        return false;
    }

    @Unique
    @CreateStatic
    private static boolean neoforge$isForge() {
        return true; // This means NeoForge too in Architectury.
    }

    @Unique
    @CreateStatic
    private static boolean neoforge$isForgeLike() {
        return true;
    }

    @Unique
    @CreateStatic
    private static boolean neoforge$isMinecraftForge() {
        return false;
    }

    @Unique
    @CreateStatic
    private static boolean neoforge$isNeoForge() {
        return true;
    }
}
