// Changed for Vilt, 28 December 2026.
package xyz.bluspring.kilt.loader.mixin

import com.bawnorton.mixinsquared.api.MixinCanceller

class KiltMixinCanceller : MixinCanceller {
    private val cancelledMixins = listOf(
        "committee.nova.mkb.mixin.MixinKeyBinding",
        "committee.nova.mkb.mixin.MixinStickyKeyBinding",
        "org.violetmoon.quark.mixin.mixins.client.accessor.AccessorCustomCreativeSlot",
        "org.violetmoon.quark.mixin.mixins.ConcretePowderBlockMixin",
        "org.violetmoon.quark.mixin.mixins.ProjectileUtilMixin",
        "dev.ghen.thirst.foundation.mixin.MixinPotionItem",
        "com.lowdragmc.lowdraglib.forge.core.mixins.BlockRenderDispatcherMixin",
        "fuzs.nightconfigfixes.mixin.ConfigParserFabricMixin", // Replaced by ConfigParserTransform in Kilt
        "io.github.fabricators_of_create.porting_lib.resources.mixin.common.SimplePreparableReloadListenerMixin", // We handle this ourselves.
        "io.github.fabricators_of_create.porting_lib.loot.mixin.LootDataTypeMixin", // we handle this ourselves.
        "io.github.fabricators_of_create.porting_lib.attributes.mixin.common.DataFixersMixin", // we handle this ourselves too, for the most part.
    )

    /** NeoForge's own loading screen. Vilt has no code in it and shows Minecraft's, which the same mods change too. */
    private val loadingScreen = "net.neoforged.neoforge.client.loading.NeoForgeLoadingOverlay"

    override fun shouldCancel(targetClassNames: List<String>, mixinClassName: String): Boolean {
        return cancelledMixins.contains(mixinClassName)
            || targetClassNames.singleOrNull()?.replace('/', '.') == loadingScreen && !mixinClassName.startsWith("xyz.bluspring.")
    }
}
