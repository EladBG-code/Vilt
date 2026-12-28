// Changed for Vilt, 28 December 2026.
package xyz.bluspring.kilt.compat.fabric.mixin.geckolib;

import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import software.bernie.geckolib.GeckoLibClient;
import xyz.bluspring.kilt.helpers.mixin.CreateStatic;

@IfModLoaded("geckolib")
@Mixin(GeckoLibClient.class)
public abstract class GeckoLibClientMixin {
    @Unique
    @CreateStatic
    private static void init() {
        // This isn't API, why do people do this?
    }
}
