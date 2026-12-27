// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.mixin.client;

import net.neoforged.neoforge.common.extensions.TooltipFlagExtension;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.TooltipFlag;

/**
 * NeoForge gives tooltips on the screen a flag of its own that knows the held keys. Fabric mods compare the flag with
 * Minecraft's two, so here those know the keys.
 */
@Mixin(TooltipFlag.Default.class)
public abstract class TooltipFlagDefaultMixin implements TooltipFlagExtension {
    @Override
    public boolean hasControlDown() {
        return kilt$canAskForKeys() && Screen.hasControlDown();
    }

    @Override
    public boolean hasShiftDown() {
        return kilt$canAskForKeys() && Screen.hasShiftDown();
    }

    @Override
    public boolean hasAltDown() {
        return kilt$canAskForKeys() && Screen.hasAltDown();
    }

    /** The server in the same game and the threads that index items make tooltips too. */
    @Unique
    private static boolean kilt$canAskForKeys() {
        var minecraft = Minecraft.getInstance();
        return minecraft != null && minecraft.isSameThread();
    }
}
