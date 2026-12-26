package com.lyphodium.pingout.mixin;

import com.lyphodium.pingout.integration.ModMenuHeadRenderer;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public class MouseHandlerMixin {
	@Inject(method = "onPress", at = @At("HEAD"), cancellable = true)
	private void pingout$onPress(long window, int button, int action, int mods, CallbackInfo ci) {
		if (action == InputConstants.PRESS && button == InputConstants.MOUSE_BUTTON_LEFT && ModMenuHeadRenderer.handleAuthorClick()) {
			ci.cancel();
		}
	}
}
