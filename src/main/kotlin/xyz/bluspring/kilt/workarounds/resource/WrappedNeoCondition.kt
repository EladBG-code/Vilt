// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.workarounds.resource

import com.mojang.serialization.MapCodec
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceCondition
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceConditionType
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceConditions
import net.minecraft.core.Holder
import net.minecraft.core.HolderLookup
import net.minecraft.core.Registry
import net.minecraft.resources.ResourceKey
import net.minecraft.resources.ResourceLocation
import net.minecraft.tags.TagKey
import net.neoforged.neoforge.common.conditions.ICondition
import net.neoforged.neoforge.common.conditions.ICondition.IContext
import net.neoforged.neoforge.registries.NeoForgeRegistries

data class WrappedNeoCondition<C : ICondition>(val wrapped: C) : ResourceCondition {
    override fun getType(): ResourceConditionType<*> {
        return getOrRegister(this.wrapped.codec())
    }

    override fun test(registryLookup: HolderLookup.Provider?): Boolean {
        return this.wrapped.test(
            listenerContext.get() ?: if (registryLookup == null)
                IContext.EMPTY
            else
                object : IContext {
                    override fun <T> getAllTags(registry: ResourceKey<out Registry<T>>): Map<ResourceLocation, Collection<Holder<T>>> {
                        return registryLookup.lookupOrThrow(registry).listTags().toList()
                            .associate { it.key().location to it.toList() }
                    }

                    override fun <T> getTag(key: TagKey<T>): Collection<Holder<T>> {
                        return registryLookup.lookup(key.registry)
                            .flatMap { it.get(key) }
                            .map { it.toList() }
                            .orElse(emptyList())
                    }
                }
        )
    }

    companion object {
        private val listenerContext = ThreadLocal<IContext>()

        /**
         * Lets the conditions that are tested in the meantime see what a reload listener knows. That is mainly the tags:
         * the registries, which is all that Fabric gives to a condition, only get them once everything has been loaded.
         */
        @JvmStatic
        fun withContext(context: IContext, action: Runnable) {
            listenerContext.set(context)

            try {
                action.run()
            } finally {
                listenerContext.remove()
            }
        }

        @JvmField val CODEC_TO_TYPE_REGISTRY: MutableMap<MapCodec<out ICondition>, ResourceConditionType<*>> = mutableMapOf()

        // Loot tables, predicates and item modifiers are read at the same time, and more than one of them may be the first to ask for a condition.
        @Synchronized
        @JvmStatic @JvmOverloads
        fun <C : ICondition> getOrRegister(codec: MapCodec<C>, id: ResourceLocation = NeoForgeRegistries.CONDITION_SERIALIZERS.getKey(codec)
            ?: throw IllegalStateException("Condition $codec was not registered to NeoForge!")
        ): ResourceConditionType<WrappedNeoCondition<C>> {
            if (CODEC_TO_TYPE_REGISTRY.contains(codec))
                return CODEC_TO_TYPE_REGISTRY[codec]!! as ResourceConditionType<WrappedNeoCondition<C>>

            val type = ResourceConditionType.create(id, codec.xmap(::WrappedNeoCondition, WrappedNeoCondition<C>::wrapped))
            CODEC_TO_TYPE_REGISTRY[codec] = type
            ResourceConditions.register(type)
            return type
        }
    }
}
