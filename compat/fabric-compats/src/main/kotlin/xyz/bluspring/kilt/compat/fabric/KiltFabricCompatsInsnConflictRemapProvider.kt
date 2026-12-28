// Changed for Vilt, 28 December 2026.
package xyz.bluspring.kilt.compat.fabric

import xyz.bluspring.kilt.api.remapping.InsnConflictRemapProvider

class KiltFabricCompatsInsnConflictRemapProvider : InsnConflictRemapProvider {
    override fun remapMethod(owner: String, name: String, descriptor: String): String {
        if (owner == "virtuoel/pehkui/api/ScaleType") {
            if ((name == "getScaleChangedEvent" || name == "getPreTickEvent" || name == "getPostTickEvent") && descriptor == "Ljava/util/Collection;") {
                return $$"kilt$pehkui$$$name"
            }
        }

        // A bucket is 81000 for Architectury on Fabric and 1000 on NeoForge, which is what the fluids and the recipes of NeoForge mods are counted in.
        if (name == "bucketAmount" && (owner == "dev/architectury/fluid/FluidStack" || owner == "dev/architectury/hooks/fluid/FluidStackHooks")) {
            return $$"neoforge$bucketAmount"
        }

        // Architectury is there as its file for Fabric, but a NeoForge mod has to do what it does on NeoForge.
        if (owner == "dev/architectury/platform/Platform" && name in LOADER_QUESTIONS) {
            return $$"neoforge$$$name"
        }

        return super.remapMethod(owner, name, descriptor)
    }

    companion object {
        private val LOADER_QUESTIONS = setOf("isFabric", "isForge", "isForgeLike", "isMinecraftForge", "isNeoForge")
    }
}
