// Written for Vilt, 28 December 2026.
package xyz.bluspring.kilt.compat.neoconfig

import com.moulberry.mixinconstraints.ConstraintsMixinPlugin
import xyz.bluspring.kilt.api.compatibility.ModBridgeStrategy

class KiltNeoConfigMixinPlugin : ConstraintsMixinPlugin() {
    override fun shouldApplyMixin(targetClassName: String, mixinClassName: String): Boolean {
        // The version for NeoForge has the same ID, but not the classes that are bridged here, and needs no bridge.
        return ModBridgeStrategy.checkFabricExists("forgeconfigapiport") && super.shouldApplyMixin(targetClassName, mixinClassName)
    }
}
