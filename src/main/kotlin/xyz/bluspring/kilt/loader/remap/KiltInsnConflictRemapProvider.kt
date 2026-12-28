// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.loader.remap

import net.fabricmc.loader.api.FabricLoader
import xyz.bluspring.kilt.api.remapping.InsnConflictRemapProvider

class KiltInsnConflictRemapProvider : InsnConflictRemapProvider {
    private val mappingResolver = FabricLoader.getInstance().mappingResolver

    private val potionBrewingMapped = KiltRemapper.remapClass("net/minecraft/world/item/alchemy/PotionBrewing\$Mix")
    private val pbFromMapped = mappingResolver.mapFieldName("intermediary", "net.minecraft.class_1845\$class_1846", "field_8962", "Ljava/lang/Object;")
    private val pbToMapped = mappingResolver.mapFieldName("intermediary", "net.minecraft.class_1845\$class_1846", "field_8961", "Ljava/lang/Object;")

    // Every method call in every mod is compared with these, so their names in the running game are looked up once.
    private val mobEffectInstance = KiltRemapper.remapClass("net/minecraft/world/effect/MobEffectInstance")
    private val level = KiltRemapper.remapClass("net/minecraft/world/level/Level")
    private val serverLevel = KiltRemapper.remapClass("net/minecraft/server/level/ServerLevel")
    private val clientLevel = KiltRemapper.remapClass("net/minecraft/client/multiplayer/ClientLevel")
    private val potionBrewing = KiltRemapper.remapClass("net/minecraft/world/item/alchemy/PotionBrewing")

    override fun remapMethod(owner: String, name: String, descriptor: String): String {
        when (owner) {
            "net/minecraftforge/fluids/FluidStack" ->
                when (name) {
                    "getAmount" -> return $$"forge$getAmount"
                    "writeToPacket" -> return $$"forge$writeToPacket"
                }

            "net/minecraft/world/effect/MobEffectInstance", mobEffectInstance ->
                when (name) {
                    "getCures" -> return $$"neoforge$getCures"
                }

            // Porting Lib has a method of the same name and type here, for its own kind of parts.
            "net/minecraft/world/level/Level", level,
            "net/minecraft/server/level/ServerLevel", serverLevel,
            "net/minecraft/client/multiplayer/ClientLevel", clientLevel,
            "net/neoforged/neoforge/common/extensions/ILevelExtension" ->
                when (name) {
                    "getPartEntities" -> return $$"kilt$getPartEntities"
                }

            "net/minecraft/world/item/alchemy/PotionBrewing", potionBrewing -> {
                when (name) {
                    "getRecipes" -> return $$"neoforge$getRecipes"
                }
            }
        }

        return super.remapMethod(owner, name, descriptor)
    }

    override fun remapField(owner: String, name: String, descriptor: String): String {
        return super.remapField(owner, name, descriptor)
    }
}
