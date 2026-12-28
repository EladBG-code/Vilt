// Changed for Vilt, 27 December 2026.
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

        // Vilt runs Architectury for Fabric, which tells everyone who asks that this is Fabric. A NeoForge mod has to do what it does on NeoForge.
        if (owner == "dev/architectury/platform/Platform" && (name == "isFabric" || name == "isForge" || name == "isForgeLike" || name == "isNeoForge")) {
            return $$"neoforge$$$name"
        }

        return super.remapMethod(owner, name, descriptor)
    }
}