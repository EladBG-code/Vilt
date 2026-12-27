// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.loader.remap.fixers.mixin

import xyz.bluspring.kilt.loader.remap.KiltRemapper

/**
 * Methods of Minecraft that NeoForge gave more parameters, and that Vilt has in both versions. A mixin of a NeoForge mod
 * that names one without its parameters means NeoForge's. By the name alone it would be sent to Minecraft's, where its
 * own parameters do not fit.
 */
object ReplacedMethods {
    /**
     * @property isWhole NeoForge's version does the work itself. If not, it passes everything on to Minecraft's, and that
     * is where a mixin finds the code it looks for, unless it takes NeoForge's parameters.
     */
    private class Method(val owner: String, val name: String, val descriptor: String, val isWhole: Boolean)

    private val METHODS = listOf(
        Method(
            "net/minecraft/client/renderer/block/model/ItemOverrides", "bakeModel",
            "(Lnet/minecraft/client/resources/model/ModelBaker;Lnet/minecraft/client/resources/model/UnbakedModel;Lnet/minecraft/client/renderer/block/model/ItemOverride;Ljava/util/function/Function;)Lnet/minecraft/client/resources/model/BakedModel;",
            isWhole = true
        ),
        Method(
            "net/minecraft/core/dispenser/ShearsDispenseItemBehavior", "tryShearLivingEntity",
            "(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/item/ItemStack;)Z",
            isWhole = true
        ),
        Method(
            "net/minecraft/world/entity/Entity", "playCombinationStepSounds",
            "(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;)V",
            isWhole = false
        ),
        Method(
            "net/minecraft/world/entity/Entity", "playMuffledStepSound",
            "(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;)V",
            isWhole = false
        ),
        Method(
            "net/minecraft/world/item/AxeItem", "evaluateNewBlockState",
            "(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/item/context/UseOnContext;)Ljava/util/Optional;",
            isWhole = true
        ),
        Method(
            "net/minecraft/world/level/block/ConcretePowderBlock", "shouldSolidify",
            "(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/material/FluidState;)Z",
            isWhole = true
        ),
        Method(
            "net/minecraft/world/level/block/ConcretePowderBlock", "touchesLiquid",
            "(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z",
            isWhole = true
        ),
        Method(
            "net/minecraft/world/level/block/CropBlock", "getGrowthSpeed",
            "(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)F",
            isWhole = false
        ),
        Method(
            "net/minecraft/world/level/block/FireBlock", "checkBurnOut",
            "(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;ILnet/minecraft/util/RandomSource;ILnet/minecraft/core/Direction;)V",
            isWhole = true
        )
    )

    /**
     * NeoForge's version of a method that a mixin names without parameters, if that is the one to change.
     *
     * @param handlerDescriptor the descriptor of the mixin's own method, if it is an `@Inject`
     */
    fun find(classTargets: Collection<String>, name: String, handlerDescriptor: String?): String? {
        val method = METHODS.firstOrNull { it.name == name && classTargets.contains(it.owner) } ?: return null
        val parameters = method.descriptor.substringBefore(')')

        if (!method.isWhole && handlerDescriptor?.startsWith(parameters) != true)
            return null

        return name + KiltRemapper.remapDescriptor(method.descriptor)
    }
}
