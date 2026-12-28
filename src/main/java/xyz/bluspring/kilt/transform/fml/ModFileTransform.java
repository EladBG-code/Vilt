// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.transform.fml;

import java.util.Map;

import net.lenni0451.classtransform.InjectionCallback;
import net.lenni0451.classtransform.annotations.CInline;
import net.lenni0451.classtransform.annotations.CShadow;
import net.lenni0451.classtransform.annotations.CTarget;
import net.lenni0451.classtransform.annotations.CTransformer;
import net.lenni0451.classtransform.annotations.injection.CInject;
import net.neoforged.fml.loading.moddiscovery.ModFile;
import net.neoforged.fml.loading.moddiscovery.ModFileInfo;
import net.neoforged.neoforgespi.language.ModFileScanData;
import net.neoforged.neoforgespi.locating.IModFile;
import net.neoforged.neoforgespi.locating.ModFileDiscoveryAttributes;
import xyz.bluspring.kilt.loader.mod.NeoForgeMod;

/**
 * FML's mod files get two more constructors in Kilt, which leave some of the fields empty that mods ask for. FML's
 * classes are loaded long before there are mixins.
 */
@CTransformer(ModFile.class)
public class ModFileTransform {
    @CShadow
    private ModFileDiscoveryAttributes discoveryAttributes;

    @CShadow
    private Map<String, Object> fileProperties;

    @CShadow
    private ModFileScanData fileModFileScanData;

    @CInline
    @CInject(
        method = "<init>(Lxyz/bluspring/kilt/loader/mod/NeoForgeMod;Lnet/neoforged/fml/loading/moddiscovery/ModFileInfo;)V",
        target = @CTarget("RETURN")
    )
    private void kilt$fillNeoForgeFile(NeoForgeMod mod, ModFileInfo info, InjectionCallback callback) {
        this.discoveryAttributes = mod.getDiscoveryAttributes();
    }

    @CInline
    @CInject(method = "<init>(Lnet/neoforged/neoforgespi/locating/IModFile;)V", target = @CTarget("RETURN"))
    private void kilt$fillFabricFile(IModFile file, InjectionCallback callback) {
        this.discoveryAttributes = file.getDiscoveryAttributes();
        this.fileProperties = Map.of();
        this.fileModFileScanData = file.getScanResult();
    }
}
