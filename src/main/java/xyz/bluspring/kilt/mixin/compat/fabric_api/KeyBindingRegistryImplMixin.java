// Written for Vilt, 28 December 2026.
package xyz.bluspring.kilt.mixin.compat.fabric_api;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.fabricmc.fabric.impl.client.keybinding.KeyBindingRegistryImpl;
import net.minecraft.client.Options;
import net.neoforged.neoforge.client.loading.ClientModLoader;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * NeoForge mods can use Fabric API too (Do a Barrel Roll), and they start after the game has made its options, when Fabric takes no more keys.
 * Those are read once more when all the mods have loaded, and then Fabric adds the keys that it has been given until then.
 */
@Mixin(KeyBindingRegistryImpl.class)
public abstract class KeyBindingRegistryImplMixin {
    @ModifyExpressionValue(
        method = "registerKeyBinding",
        at = @At(value = "FIELD", target = "Lnet/minecraft/client/Minecraft;options:Lnet/minecraft/client/Options;", opcode = Opcodes.GETFIELD)
    )
    private static Options kilt$takeKeysWhileModsLoad(Options original) {
        return ClientModLoader.isLoading() ? null : original;
    }
}
