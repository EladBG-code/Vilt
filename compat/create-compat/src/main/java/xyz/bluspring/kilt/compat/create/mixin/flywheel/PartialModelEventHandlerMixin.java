// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.compat.create.mixin.flywheel;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Flywheel for Fabric gives no model at all for a part whose model was not loaded, and Flywheel for NeoForge gives
 * the missing model. NeoForge mods only know the second: they draw what they get, and nothing at all stops the game.
 */
@IfModLoaded("flywheel")
@Pseudo
@Mixin(targets = "dev.engine_room.flywheel.lib.model.baked.PartialModelEventHandler")
public abstract class PartialModelEventHandlerMixin {
    @ModifyExpressionValue(method = "onBakingCompleted", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/resources/model/ModelManager;getModel(Lnet/minecraft/resources/ResourceLocation;)Lnet/minecraft/client/resources/model/BakedModel;"))
    private static BakedModel kilt$flywheel$useMissingModel(BakedModel original, ModelManager manager) {
        return original != null ? original : manager.getMissingModel();
    }
}
