// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects;

import java.util.regex.Pattern;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.FileUtil;
import net.neoforged.neoforge.common.NeoForgeMod;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FileUtil.class)
public abstract class FileUtilInject {
    private static final Pattern RESERVED_WINDOWS_FILENAMES_NEOFORGE = Pattern.compile(".*\\.|(?:CON|PRN|AUX|NUL|CLOCK\\$|CONIN\\$|CONOUT\\$|(?:COM|LPT)[¹²³0-9])(?:\\..*)?", 2);

    @ModifyExpressionValue(method = {"findAvailableName", "isPathPortable"}, at = @At(value = "FIELD", target = "Lnet/minecraft/FileUtil;RESERVED_WINDOWS_FILENAMES:Ljava/util/regex/Pattern;"))
    private static Pattern kilt$useNamesOfNeoForge(Pattern original) {
        return NeoForgeMod.getProperFilenameValidation() ? RESERVED_WINDOWS_FILENAMES_NEOFORGE : original;
    }
}
