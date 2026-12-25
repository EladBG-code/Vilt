// TRACKED HASH: d2c363dd841c4bf27dd0d480abbc0a106d8e20ce
// Changed for Vilt, 25 December 2026.
package xyz.bluspring.kilt.injects.world.level.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.bluspring.kilt.injections.world.level.block.PoweredRailBlockInjection;

@Mixin(Blocks.class)
public class BlocksInject {
    @Shadow @Final public static Block POWERED_RAIL;

    // Kilt: Neo makes it with the constructor that takes "isPoweredRail". Without that,
    //       powered rails and activator rails count as the same rail and switch each other on.
    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void kilt$markPoweredRail(CallbackInfo ci) {
        if (POWERED_RAIL instanceof PoweredRailBlockInjection rail)
            rail.kilt$setActivator(true);
    }

    // oh sweet dear jebediah and of all jesus with christ, what in the fuck
    // i hope to god this doesn't break anything in fabric, because if it does,
    // we need to find a way that doesn't use this.

    // ignore what i said above, literally nothing works if i do this
    /*@Redirect(at = @At(value = "INVOKE", target = "Ljava/util/Iterator;hasNext()Z"), method = "<clinit>")
    private static boolean kilt$disableIdMapCaching(Iterator instance) {
        return false;
    }*/
}