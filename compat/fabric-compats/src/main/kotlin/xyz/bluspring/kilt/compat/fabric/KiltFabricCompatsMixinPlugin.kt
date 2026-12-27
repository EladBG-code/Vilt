// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.compat.fabric

import com.moulberry.mixinconstraints.MixinConstraints
import net.fabricmc.loader.api.FabricLoader
import org.objectweb.asm.tree.ClassNode
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin
import org.spongepowered.asm.mixin.extensibility.IMixinInfo
import xyz.bluspring.kilt.api.compatibility.KiltModCompatBridgeManager
import xyz.bluspring.kilt.helpers.mixin.MixinExtensionHelper
import xyz.bluspring.kilt.loader.KiltLoader

class KiltFabricCompatsMixinPlugin : IMixinConfigPlugin {
    lateinit var mixinPackage: String

    override fun onLoad(mixinPackage: String) {
        this.mixinPackage = mixinPackage
    }

    override fun getRefMapperConfig(): String? {
        return null
    }

    override fun shouldApplyMixin(targetClassName: String, mixinClassName: String): Boolean {
        val modId = mixinClassName.removePrefix("$mixinPackage.").replaceAfter(".", "").removeSuffix(".")

        val fabricModId = ONLY_FOR_FABRIC[modId]
        if (fabricModId != null && (!FabricLoader.getInstance().isModLoaded(fabricModId) || KiltLoader.instance.hasMod(fabricModId)))
            return false

        if (modId == "everycompat")
            return KiltModCompatBridgeManager.isActive("everycomp") && MixinConstraints.shouldApplyMixin(targetClassName, mixinClassName)

        if (modId == "accessories")
            return FabricLoader.getInstance().isModLoaded("accessories")
                && !KiltLoader.instance.hasMod("accessories")
                && KiltLoader.instance.hasMod("cclayer")
                && MixinConstraints.shouldApplyMixin(targetClassName, mixinClassName)

        if (modId == "cctweaked")
            return KiltLoader.instance.hasMod("computercraft") && MixinConstraints.shouldApplyMixin(targetClassName, mixinClassName)

        if (modId == "jade_forge")
            return KiltLoader.instance.hasMod("jade") && MixinConstraints.shouldApplyMixin(targetClassName, mixinClassName)

        if (modId == "athena_multi")
            return KiltModCompatBridgeManager.isActive("athena") && MixinConstraints.shouldApplyMixin(targetClassName, mixinClassName)

        return MixinConstraints.shouldApplyMixin(targetClassName, mixinClassName)
    }

    override fun acceptTargets(
        myTargets: Set<String?>?,
        otherTargets: Set<String?>?
    ) {
    }

    override fun getMixins(): List<String?>? {
        return null
    }

    override fun preApply(
        targetClassName: String?,
        targetClass: ClassNode?,
        mixinClassName: String?,
        mixinInfo: IMixinInfo?
    ) {
        MixinExtensionHelper.preApply(targetClassName, targetClass, mixinClassName, mixinInfo)
    }

    override fun postApply(
        targetClassName: String?,
        targetClass: ClassNode?,
        mixinClassName: String?,
        mixinInfo: IMixinInfo?
    ) {
        MixinExtensionHelper.postApply(targetClassName, targetClass, mixinClassName, mixinInfo)
    }

    private companion object {
        /**
         * What the packages here give to the Fabric version of a mod, its NeoForge version has already. That one has classes of the same names with
         * other members, so these mixins would stop the game. By the package, the mod's ID.
         */
        val ONLY_FOR_FABRIC = mapOf(
            "appleskin" to "appleskin",
            "creativecore" to "creativecore",
            "explorers_compass" to "explorerscompass",
            "jei" to "jei",
            "natures_compass" to "naturescompass",
            "pehkui" to "pehkui",
            "sophisticatedcore" to "sophisticatedcore",
        )
    }
}
