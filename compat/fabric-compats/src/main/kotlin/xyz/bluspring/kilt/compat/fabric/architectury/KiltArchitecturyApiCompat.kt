// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.compat.fabric.architectury

import dev.architectury.core.item.ArchitecturyBucketItem
import dev.architectury.event.EventResult
import dev.architectury.event.events.client.ClientLifecycleEvent
import dev.architectury.event.events.common.EntityEvent
import dev.architectury.event.events.common.LifecycleEvent
import dev.architectury.utils.OptionalSupplier
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.Minecraft
import net.minecraft.core.Registry
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.ResourceKey
import net.minecraft.world.InteractionResult
import net.neoforged.bus.api.Event
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.ModLoadingContext
import net.neoforged.fml.event.IModBusEvent
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent
import net.neoforged.neoforge.event.EventHooks
import net.neoforged.neoforge.fluids.capability.wrappers.FluidBucketWrapper
import net.neoforged.neoforge.registries.RegisterEvent
import xyz.bluspring.kilt.Kilt
import xyz.bluspring.kilt.api.event.UnhandledLivingDeathCallback
import xyz.bluspring.kilt.loader.mod.NeoForgeMod
import xyz.bluspring.kilt.loader.mod.fabric.WrappedFabricModContainer
import java.util.function.Consumer
import java.util.function.Supplier

object KiltArchitecturyApiCompat {
    fun initCommon() {
        EntityEvent.ANIMAL_TAME.register { animal, player ->
            if (EventHooks.onAnimalTame(animal, player))
                EventResult.interruptDefault()
            else
                EventResult.pass()
        }

        UnhandledLivingDeathCallback.EVENT.register { entity, source ->
            EntityEvent.LIVING_DEATH.invoker().die(entity, source).isFalse
        }

        val eventBus = WrappedFabricModContainer.get(FabricLoader.getInstance().getModContainer("architectury").orElseThrow()).eventBus

        // Architectury has set up the Fabric mods by now. Those that listen from here on are the NeoForge mods, and their setup comes with these events.
        LifecycleEvent.SETUP.clearListeners()
        eventBus.addListener(FMLCommonSetupEvent::class.java) { LifecycleEvent.SETUP.invoker().run() }

        if (FMLEnvironment.dist.isClient) {
            ClientLifecycleEvent.CLIENT_SETUP.clearListeners()
            eventBus.addListener(FMLClientSetupEvent::class.java) { ClientLifecycleEvent.CLIENT_SETUP.invoker().stateChanged(Minecraft.getInstance()) }
        }

        // NeoForge gives this to plain bucket items only, so there Architectury registers it for its own ones.
        eventBus.addListener(RegisterCapabilitiesEvent::class.java) { event ->
            for (bucket in BuiltInRegistries.ITEM.filterIsInstance<ArchitecturyBucketItem>()) {
                event.registerItem(Capabilities.FluidHandler.ITEM, { stack, _ -> FluidBucketWrapper(stack) }, bucket)
            }
        }
    }

    /** The NeoForge mod that is being loaded or that handles an event of its own right now, if there is one. */
    private val activeMod: NeoForgeMod?
        get() = Kilt.loader.getMod(ModLoadingContext.get().activeContainer.modId)

    /** On NeoForge, Architectury does some things in an event of the mod's own bus. This does them there too, if it is a NeoForge mod that asks. */
    @JvmStatic
    fun <T> inEventOfNeoForgeMod(event: Class<T>, action: Consumer<T>): Boolean where T : Event, T : IModBusEvent {
        val mod = activeMod ?: return false
        mod.eventBus.addListener(event, action)
        return true
    }

    private val registrations = mutableMapOf<String, ModRegistrations>()

    /**
     * Listens on the mod's own event bus from the moment that Architectury's registries are first asked for that mod, as it does itself on NeoForge:
     * a mod may well register its things in its own [RegisterEvent] listener, and those are looked at after that listener.
     */
    @JvmStatic
    fun listenForRegisterEvents(modId: String) {
        val mod = Kilt.loader.getMod(modId) ?: return // Fabric mods register at once.
        registrations.getOrPut(modId) { ModRegistrations(mod.eventBus) }
    }

    /**
     * Keeps a registration of a NeoForge mod until the [RegisterEvent] of that registry reaches the mod.
     *
     * @return false if it has to be registered now, because the mod is a Fabric mod or because the event has come already.
     */
    @JvmStatic
    fun delayForRegisterEvent(modId: String, registry: ResourceKey<out Registry<*>>, onRegister: Runnable): Boolean {
        return registrations[modId]?.delay(registry, onRegister) ?: false
    }

    private class ModRegistrations(eventBus: IEventBus) {
        private val waiting = mutableMapOf<ResourceKey<out Registry<*>>, MutableList<Runnable>>()
        private val registered = mutableSetOf<ResourceKey<out Registry<*>>>()

        init {
            eventBus.addListener(RegisterEvent::class.java) { event ->
                // What the waiting ones register in their turn doesn't wait anymore.
                registered.add(event.registryKey)
                waiting.remove(event.registryKey)?.forEach(Runnable::run)
            }
        }

        fun delay(registry: ResourceKey<out Registry<*>>, onRegister: Runnable): Boolean {
            if (registry in registered)
                return false

            waiting.getOrPut(registry) { mutableListOf() }.add(onRegister)
            return true
        }
    }

    /**
     * Runs an action that needs the given things. While a NeoForge mod is being loaded they may not be registered yet, and then the action is run in
     * the given event of that mod, which is where Architectury runs it on NeoForge.
     */
    @JvmStatic
    fun <T> whenRegistered(event: Class<T>, action: Runnable, vararg things: Supplier<*>) where T : Event, T : IModBusEvent {
        val mod = activeMod

        if (mod == null || things.all(::isRegistered)) {
            action.run()
        } else {
            mod.eventBus.addListener(event) { action.run() }
        }
    }

    private fun isRegistered(thing: Supplier<*>): Boolean {
        if (thing is OptionalSupplier<*>)
            return thing.isPresent

        return try {
            thing.get() != null
        } catch (_: NullPointerException) { // This is what the holders of NeoForge and of Architectury throw before that.
            false
        }
    }

    /*fun eventBusToArchitectury(result: Event.Result): EventResult {
        return when (result) {
            Event.Result.ALLOW -> EventResult.interruptTrue()
            Event.Result.DEFAULT -> EventResult.pass()
            Event.Result.DENY -> EventResult.interruptFalse()
            else -> EventResult.pass()
        }
    }*/

    fun vanillaToArchitectury(result: InteractionResult): EventResult {
        return when (result) {
            InteractionResult.PASS -> EventResult.pass()
            InteractionResult.FAIL -> EventResult.interruptFalse()
            InteractionResult.SUCCESS -> EventResult.interruptTrue()
            else -> EventResult.interruptDefault()
        }
    }
}
