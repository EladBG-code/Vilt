// Written for Vilt, 28 December 2026.
package xyz.bluspring.kilt.helpers;

import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

/**
 * Writes and reads a packet of a NeoForge mod the way {@link NetworkRegistry#getCodec} says.
 *
 * <p>NeoForge asks that method for every packet, and mods change its answer: owo-lib gives one codec for both directions, and only there it is
 * replaced by the one for the packet's direction. In Vilt it is Fabric API that writes and reads the packets, with the codec it was given.</p>
 *
 * @param given the codec that the mod registered, for when the method has none
 */
public record PayloadCodec<B extends FriendlyByteBuf, T extends CustomPacketPayload>(
    StreamCodec<? super B, T> given, ResourceLocation id, ConnectionProtocol protocol, PacketFlow flow
) implements StreamCodec<B, T> {
    @Override
    public T decode(B buffer) {
        return this.codec().decode(buffer);
    }

    @Override
    public void encode(B buffer, T payload) {
        this.codec().encode(buffer, payload);
    }

    @SuppressWarnings("unchecked")
    private StreamCodec<? super B, T> codec() {
        var codec = (StreamCodec<? super B, T>) NetworkRegistry.getCodec(this.id, this.protocol, this.flow);
        return codec != null ? codec : this.given;
    }
}
