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

        FABRIC_FILE_ONLY[modId]?.let { id ->
            return FabricLoader.getInstance().isModLoaded(id) && !KiltLoader.instance.hasMod(id) && MixinConstraints.shouldApplyMixin(targetClassName, mixinClassName)
        }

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

    companion object {
        /**
         * Vilt: the folders of mixins that are for a mod's Fabric file alone, each with the ID of that mod. They give it what its NeoForge file has
         * by itself, in classes of the same names that look different inside. Fabric Loader has the mod whichever of the two files is installed,
         * so [com.moulberry.mixinconstraints.annotations.IfModLoaded] is not enough for these.
         */
        private val FABRIC_FILE_ONLY = mapOf(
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
