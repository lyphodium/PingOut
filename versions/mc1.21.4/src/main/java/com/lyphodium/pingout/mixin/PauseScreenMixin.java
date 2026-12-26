package com.lyphodium.pingout.mixin;

import com.lyphodium.pingout.PingOutController;
import net.minecraft.client.gui.screens.PauseScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PauseScreen.class)
public class PauseScreenMixin {
	@Inject(method = "onDisconnect", at = @At("HEAD"))
	private void pingout$onManualDisconnect(CallbackInfo ci) {
		PingOutController.onIntentionalDisconnect();
	}
}
