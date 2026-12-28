// Changed for Vilt, 28 December 2026.
package xyz.bluspring.kilt.mixin.workarounds.method_remap_workaround;

import net.neoforged.neoforge.common.extensions.ICommonPacketListener;
import org.spongepowered.asm.mixin.Implements;
import org.spongepowered.asm.mixin.Interface;
import org.spongepowered.asm.mixin.Intrinsic;
import org.spongepowered.asm.mixin.Mixin;
import xyz.bluspring.kilt.workarounds.ICommonPacketListenerWorkaround;

import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;

@Implements(@Interface(iface = ICommonPacketListenerWorkaround.class, prefix = "kilt$i$", remap = Interface.Remap.NONE))
@Mixin(ICommonPacketListener.class)
public interface ICommonPacketListenerMixin extends ICommonPacketListenerWorkaround {
    @Override
    void send(Packet<?> packet);

    // In the running game these two carry the names of Minecraft's own methods, and mods call them by NeoForge's.

    @Intrinsic
    default void kilt$i$disconnect(Component reason) {
        ((ICommonPacketListener) this).disconnect(reason);
    }

    @Intrinsic
    default Connection kilt$i$getConnection() {
        return ((ICommonPacketListener) this).getConnection();
    }
}
