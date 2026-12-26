package com.lyphodium.pingout.mixin;

import com.lyphodium.pingout.PingOutHighlighter;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ChatComponent.class)
public class ChatComponentMixin {
	@ModifyVariable(method = "addMessage", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private Component pingout$highlightMention(Component content) {
		return PingOutHighlighter.highlightIfNeeded(content);
	}
}
