// Written for Vilt, 28 December 2026.
package xyz.bluspring.kilt.helpers;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

import net.neoforged.bus.EventBus;
import net.neoforged.bus.ListenerList;
import net.neoforged.bus.api.Event;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;
import xyz.bluspring.kilt.Kilt;

/**
 * Tells whether any mod listens to an event of NeoForge. Some events are made for every creature in every frame, and some
 * of those need more than themselves, such as the whole name of the creature. Without a listener all of that is for nobody.
 *
 * <p>In a handler that stands open for a mixin of a NeoForge mod the answer is yes, see {@code OpenHandler}.</p>
 */
public final class EventListeners {
    private static final @Nullable MethodHandle GET_LIST = findGetList();

    /** The bus makes one list for each event, and that one keeps itself up to date when a mod comes or goes. */
    private static final ClassValue<ListenerList> LISTS = new ClassValue<>() {
        @Override
        protected ListenerList computeValue(Class<?> event) {
            try {
                return (ListenerList) GET_LIST.invokeExact((EventBus) NeoForge.EVENT_BUS, event);
            } catch (Throwable e) {
                throw new IllegalStateException("The listeners of " + event.getName() + " can't be read!", e);
            }
        }
    };

    private EventListeners() {
    }

    public static boolean any(Class<? extends Event> event) {
        return GET_LIST == null || LISTS.get(event).getListeners().length > 0;
    }

    private static @Nullable MethodHandle findGetList() {
        try {
            return MethodHandles.privateLookupIn(EventBus.class, MethodHandles.lookup())
                .findVirtual(EventBus.class, "getListenerList", MethodType.methodType(ListenerList.class, Class.class));
        } catch (ReflectiveOperationException e) {
            Kilt.Companion.getLogger().warn("Vilt can't see which events mods listen to, so all of them are made.", e);
            return null;
        }
    }
}
