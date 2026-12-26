package com.lyphodium.pingout.mixin;

import com.lyphodium.pingout.PingOutController;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.multiplayer.chat.ChatListener;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.PlayerChatMessage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChatListener.class)
public class ChatListenerMixin {
	@Inject(method = "handlePlayerChatMessage", at = @At("HEAD"))
	private void pingout$onPlayerChat(PlayerChatMessage message, GameProfile profile, ChatType.Bound bound, CallbackInfo ci) {
		PingOutController.onPlayerChat(message, profile, bound);
	}

	@Inject(method = "handleDisguisedChatMessage", at = @At("HEAD"))
	private void pingout$onDisguisedChat(Component message, ChatType.Bound bound, CallbackInfo ci) {
		PingOutController.onDisguisedChat(message, bound);
	}

	@Inject(method = "handleSystemMessage", at = @At("HEAD"))
	private void pingout$onSystemChat(Component message, boolean overlay, CallbackInfo ci) {
		PingOutController.onSystemChat(message, overlay);
	}
}
