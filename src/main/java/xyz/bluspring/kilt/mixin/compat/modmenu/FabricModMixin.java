// Written for Vilt, 25 December 2026.
package xyz.bluspring.kilt.mixin.compat.modmenu;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.terraformersmc.modmenu.util.mod.Mod;
import com.terraformersmc.modmenu.util.mod.fabric.FabricMod;
import net.fabricmc.loader.api.ModContainer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.bluspring.kilt.Kilt;

import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Some of the libraries that are packed in Vilt don't tell Mod Menu that they are libraries, so it lists each of them
 * as a mod of its own. This lists them as libraries under Vilt. Everything else about them stays as they state it:
 * their name, authors, licence and links.
 */
@Pseudo
@Mixin(FabricMod.class)
public abstract class FabricModMixin {
    @Shadow @Final protected Set<Mod.Badge> badges;

    @Unique private boolean kilt$isPackedLibrary;

    @Shadow public abstract String getParent();

    @Inject(method = "<init>", at = @At("TAIL"))
    private void kilt$findPackedLibrary(ModContainer container, Set<String> modpackMods, CallbackInfo ci) {
        // The ones that have a parent or are known as a library are already out of the way.
        if (this.getParent() == null && !this.badges.contains(Mod.Badge.LIBRARY) && kilt$isPackedInVilt(container)) {
            this.kilt$isPackedLibrary = true;
            this.badges.add(Mod.Badge.LIBRARY);
        }
    }

    @ModifyReturnValue(method = "getParent", at = @At("RETURN"))
    private String kilt$listUnderVilt(String original) {
        return this.kilt$isPackedLibrary ? Kilt.MOD_ID : original;
    }

    @Unique
    private static boolean kilt$isPackedInVilt(ModContainer mod) {
        // A packed library can have others packed in it. No jar is packed this deep, the limit is there for mods that
        // contain each other.
        return Stream.iterate(mod.getContainingMod(), Optional::isPresent, parent -> parent.get().getContainingMod())
            .limit(16)
            .anyMatch(parent -> parent.get().getMetadata().getId().equals(Kilt.MOD_ID));
    }
}
