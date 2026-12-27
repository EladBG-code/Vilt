// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.mixin.workarounds.datamap_fallbacks;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.common.extensions.IItemExtension;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import xyz.bluspring.kilt.helpers.FurnaceFuels;

@Mixin(IItemExtension.class)
public interface IItemExtensionMixin {
    @ModifyReturnValue(method = "getBurnTime", at = @At("RETURN"))
    private int kilt$askFabricModsToo(int byDataMap) {
        return FurnaceFuels.getBurnTime((Item) this);
    }
}
