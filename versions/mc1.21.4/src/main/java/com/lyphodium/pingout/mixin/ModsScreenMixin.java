package com.lyphodium.pingout.mixin;

import com.lyphodium.pingout.integration.ModMenuHeadRenderer;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.terraformersmc.modmenu.gui.ModsScreen", remap = false)
public class ModsScreenMixin {
	@Inject(method = "render(Lnet/minecraft/client/gui/GuiGraphics;IIF)V", at = @At("TAIL"), require = 0)
	private void pingout$drawAuthorHead(GuiGraphics graphics, int mouseX, int mouseY, float delta, CallbackInfo ci) {
		ModMenuHeadRenderer.renderAuthorHead(this, graphics, mouseX, mouseY);
	}
}
