package com.lyphodium.pingout.mixin;

import com.lyphodium.pingout.PingOutController;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundDamageEventPacket;
import net.minecraft.network.protocol.game.ClientboundDisconnectPacket;
import net.minecraft.network.protocol.game.ClientboundLoginPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerCombatKillPacket;
import net.minecraft.network.protocol.game.ClientboundRespawnPacket;
import net.minecraft.network.protocol.game.ClientboundSetHealthPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public class ClientPacketListenerMixin {
	@Inject(method = "handleLogin", at = @At("TAIL"))
	private void pingout$onLogin(ClientboundLoginPacket packet, CallbackInfo ci) {
		PingOutController.onLoginOrRespawn(false);
	}

	@Inject(method = "handleRespawn", at = @At("TAIL"))
	private void pingout$onRespawn(ClientboundRespawnPacket packet, CallbackInfo ci) {
		PingOutController.onLoginOrRespawn(true);
	}

	@Inject(method = "handleDamageEvent", at = @At("TAIL"))
	private void pingout$onDamageEvent(ClientboundDamageEventPacket packet, CallbackInfo ci) {
		PingOutController.onDamageEvent(packet);
	}

	@Inject(method = "handleSetHealth", at = @At("TAIL"))
	private void pingout$onSetHealth(ClientboundSetHealthPacket packet, CallbackInfo ci) {
		PingOutController.onSetHealth(packet);
	}

	@Inject(method = "handlePlayerCombatKill", at = @At("TAIL"))
	private void pingout$onCombatKill(ClientboundPlayerCombatKillPacket packet, CallbackInfo ci) {
		if (packet != null) {
			PingOutController.onCombatKill(packet.getPlayerId(), packet.getMessage());
		}
	}

	@Inject(method = "handleDisconnect", at = @At("HEAD"))
	private void pingout$onServerKick(ClientboundDisconnectPacket packet, CallbackInfo ci) {
		PingOutController.onServerDisconnect(packet != null ? packet.getReason() : null, false);
	}

	@Inject(method = "onDisconnect", at = @At("HEAD"))
	private void pingout$onDisconnect(Component reason, CallbackInfo ci) {
		PingOutController.onServerDisconnect(reason, false);
	}

	@Inject(method = "sendCommand", at = @At("HEAD"), cancellable = true)
	private void pingout$onSendCommand(String command, CallbackInfo ci) {
		if (PingOutController.handleClientCommand(command)) {
			ci.cancel();
		}
	}
}
