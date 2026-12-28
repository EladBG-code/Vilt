// Changed for Vilt, 28 December 2026.
package xyz.bluspring.kilt.mixin.compat.fabric_api.network;

import net.fabricmc.fabric.api.networking.v1.ServerConfigurationNetworking;
import net.fabricmc.fabric.impl.networking.AbstractChanneledNetworkAddon;
import net.fabricmc.fabric.impl.networking.GlobalReceiverRegistry;
import net.fabricmc.fabric.impl.networking.RegistrationPayload;
import net.fabricmc.fabric.impl.networking.server.ServerConfigurationNetworkAddon;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.network.ServerConfigurationPacketListenerImpl;
import net.neoforged.neoforge.network.payload.ModdedNetworkQueryPayload;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;

@Mixin(ServerConfigurationNetworkAddon.class)
public abstract class ServerConfigurationNetworkAddonMixin extends AbstractChanneledNetworkAddon<ServerConfigurationNetworking.ConfigurationPacketHandler<?>> {
    protected ServerConfigurationNetworkAddonMixin(GlobalReceiverRegistry<ServerConfigurationNetworking.ConfigurationPacketHandler<?>> receiver, Connection connection, String description) {
        super(receiver, connection, description);
    }

    @Shadow public abstract void sendPacket(Packet<?> packet, PacketSendListener callback);
    @Shadow @Final private ServerConfigurationPacketListenerImpl handler;

    // Fabric goes on as soon as the player's side has answered its list, and then mods ask which channels that side has (Pixelmon). They only know
    // it from the answer to this question, so the question goes first.
    @Inject(method = "startConfiguration", at = @At(value = "INVOKE", target = "Lnet/fabricmc/fabric/impl/networking/server/ServerConfigurationNetworkAddon;sendInitialChannelRegistrationPacket()V"))
    private void kilt$askForNeoChannels(CallbackInfoReturnable<Boolean> cir) {
        this.sendPacket(new ModdedNetworkQueryPayload(Map.of()));
    }

    @Inject(method = "startConfiguration", at = @At(value = "INVOKE", target = "Lnet/fabricmc/fabric/impl/networking/server/ServerConfigurationNetworkAddon;sendInitialChannelRegistrationPacket()V", shift = At.Shift.AFTER))
    private void kilt$setupNeoConnection(CallbackInfoReturnable<Boolean> cir) {
        this.sendPacket(this.createRegistrationPayload(RegistrationPayload.UNREGISTER, NetworkRegistry.getInitialServerUnregisterChannels()));
        this.sendPacket(this.createRegistrationPayload(RegistrationPayload.REGISTER, NetworkRegistry.getInitialListeningChannels(this.handler.flow())));
    }
}
