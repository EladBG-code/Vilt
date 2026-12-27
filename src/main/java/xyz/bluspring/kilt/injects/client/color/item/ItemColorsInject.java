// TRACKED HASH: b90940f2b56f4abadcf439bc0d7b45a206633f68
// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.client.color.item;

import java.util.Map;

import net.neoforged.neoforge.client.ClientHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.bluspring.kilt.helpers.RegistryMap;
import xyz.bluspring.kilt.injections.client.color.item.ItemColorsInjection;
import xyz.bluspring.kilt.mixin.client.color.ItemColorsAccessor;

import net.minecraft.client.color.block.BlockColors;
import net.minecraft.client.color.item.ItemColor;
import net.minecraft.client.color.item.ItemColors;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;

@Mixin(ItemColors.class)
public abstract class ItemColorsInject implements ItemColorsInjection {
    @Inject(at = @At("RETURN"), method = "createDefault")
    private static void kilt$initForgeItemColors(BlockColors blockColors, CallbackInfoReturnable<ItemColors> cir) {
        ClientHooks.onItemColorsInit(cir.getReturnValue(), blockColors);
    }

    // The game's own field has the same name in the source, but another one while the game runs. Mods look for this one.
    private Map<Item, ItemColor> itemColors; // named directly because otherwise TFC explodes.

    @Inject(method = "<init>", at = @At("TAIL"))
    private void kilt$createForgeItemColorsWorkaround(CallbackInfo ci) {
        var colors = ((ItemColorsAccessor) this).kilt$getColorsByNumber();
        this.itemColors = RegistryMap.byEntry(BuiltInRegistries.ITEM, colors::byId, colors::addMapping);
    }

    @Override
    public Map<Item, ItemColor> kilt$getItemColors() {
        return this.itemColors;
    }
}
