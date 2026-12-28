// Changed for Vilt, 28 December 2026.
package xyz.bluspring.kilt.workarounds;

import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;

public interface ICommonPacketListenerWorkaround {
    void send(Packet<?> packet);
    void disconnect(Component reason);
    Connection getConnection();
}
