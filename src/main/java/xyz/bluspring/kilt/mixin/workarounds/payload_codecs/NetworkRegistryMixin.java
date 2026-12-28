// Written for Vilt, 28 December 2026.
package xyz.bluspring.kilt.mixin.workarounds.payload_codecs;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import xyz.bluspring.kilt.helpers.PayloadCodec;

@Mixin(NetworkRegistry.class)
public abstract class NetworkRegistryMixin {
    @WrapOperation(
        method = "register",
        at = @At(
            value = "INVOKE",
            target = "Lnet/fabricmc/fabric/api/networking/v1/PayloadTypeRegistry;register(Lnet/minecraft/network/protocol/common/custom/CustomPacketPayload$Type;Lnet/minecraft/network/codec/StreamCodec;)Lnet/minecraft/network/protocol/common/custom/CustomPacketPayload$TypeAndCodec;"
        )
    )
    private static <B extends FriendlyByteBuf, T extends CustomPacketPayload> CustomPacketPayload.TypeAndCodec<? super B, T> kilt$askForCodec(
        PayloadTypeRegistry<B> registry, CustomPacketPayload.Type<T> type, StreamCodec<? super B, T> codec,
        Operation<CustomPacketPayload.TypeAndCodec<? super B, T>> original, @Local ConnectionProtocol protocol
    ) {
        PayloadTypeRegistry<?> sent = registry;
        var isClientbound = sent == PayloadTypeRegistry.configurationS2C() || sent == PayloadTypeRegistry.playS2C();

        return original.call(registry, type, new PayloadCodec<>(codec, type.id(), protocol, isClientbound ? PacketFlow.CLIENTBOUND : PacketFlow.SERVERBOUND));
    }
}
