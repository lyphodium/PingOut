package com.lyphodium.pingout.mixin;

import com.lyphodium.pingout.PingOutController;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.protocol.common.ClientboundDisconnectPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientCommonPacketListenerImpl.class)
public abstract class ClientCommonPacketListenerImplMixin {
	@Shadow
	protected boolean isTransferring;

	@Inject(method = "handleDisconnect", at = @At("HEAD"))
	private void pingout$onServerKick(ClientboundDisconnectPacket packet, CallbackInfo ci) {
		PingOutController.onServerDisconnect(packet != null ? packet.reason() : null, this.isTransferring);
	}

	@Inject(method = "onDisconnect", at = @At("HEAD"))
	private void pingout$onDisconnect(DisconnectionDetails details, CallbackInfo ci) {
		PingOutController.onServerDisconnect(details != null ? details.reason() : null, this.isTransferring);
	}
}
