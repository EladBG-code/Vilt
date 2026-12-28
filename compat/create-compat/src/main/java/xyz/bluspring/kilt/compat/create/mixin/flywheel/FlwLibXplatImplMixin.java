// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.compat.create.mixin.flywheel;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The same as in {@link PartialModelEventHandlerMixin}, for a part that is named after the models were loaded.
 */
@IfModLoaded("flywheel")
@Pseudo
@Mixin(targets = "dev.engine_room.flywheel.impl.FlwLibXplatImpl")
public abstract class FlwLibXplatImplMixin {
    @ModifyReturnValue(method = "getBakedModel", at = @At("RETURN"))
    private BakedModel kilt$flywheel$useMissingModel(BakedModel original, ModelManager manager, ResourceLocation location) {
        return original != null ? original : manager.getMissingModel();
    }
}
