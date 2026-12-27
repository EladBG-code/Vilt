// TRACKED HASH: 0ce404d106018ee2fbf70e284692f9e57382cddd
// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.client.color.block;

import net.minecraft.client.color.block.BlockColor;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.ClientHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.bluspring.kilt.helpers.RegistryMap;
import xyz.bluspring.kilt.injections.client.color.block.BlockColorsInjection;
import xyz.bluspring.kilt.mixin.client.color.BlockColorsAccessor;

import java.util.Map;

@Mixin(BlockColors.class)
public class BlockColorsInject implements BlockColorsInjection {
    // The game's own field has the same name in the source, but another one while the game runs. Mods look for this one.
    private Map<Block, BlockColor> blockColors;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void kilt$createForgeBlockColorsWorkaround(CallbackInfo ci) {
        var colors = ((BlockColorsAccessor) this).kilt$getColorsByNumber();
        this.blockColors = RegistryMap.byEntry(BuiltInRegistries.BLOCK, colors::byId, colors::addMapping);
    }

    @Inject(at = @At("RETURN"), method = "createDefault")
    private static void kilt$initForgeBlockColors(CallbackInfoReturnable<BlockColors> cir) {
        ClientHooks.onBlockColorsInit(cir.getReturnValue());
    }

    @Override
    public Map<Block, BlockColor> kilt$getBlockColors() {
        return this.blockColors;
    }
}
