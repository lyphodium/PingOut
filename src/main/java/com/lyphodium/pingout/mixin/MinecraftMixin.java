package com.lyphodium.pingout.mixin;

import com.lyphodium.pingout.PingOutController;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public class MinecraftMixin {
	@Inject(method = "disconnectFromWorld", at = @At("HEAD"))
	private void pingout$onIntentionalDisconnect(Component reason, CallbackInfo ci) {
		PingOutController.onIntentionalDisconnect();
	}
}
