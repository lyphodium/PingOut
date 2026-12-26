package com.lyphodium.pingout;

import com.mojang.authlib.GameProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.sounds.SoundEvent;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;
import com.mojang.blaze3d.Blaze3D;
import org.lwjgl.sdl.SDLVideo;
import net.minecraft.core.Holder;

public final class PingOutPlatform {
	private PingOutPlatform() {
	}

	public static Path configDir() {
		return FMLPaths.CONFIGDIR.get();
	}

	public static boolean isModLoaded(String modId) {
		return ModList.get().isLoaded(modId);
	}

	public static void openFolder(Path path) {
		Blaze3D.openPath(path);
	}

	public static Screen currentScreen(Minecraft mc) {
		return mc.gui.screen();
	}

	public static void setScreen(Minecraft mc, Screen screen) {
		mc.gui.setScreen(screen);
	}

	public static boolean isUnfocused(Minecraft mc) {
		if (mc == null || mc.getWindow() == null) {
			return false;
		}
		return !mc.isWindowActive() || mc.getWindow().isIconified();
	}

	public static void flashTaskbar(Minecraft mc) {
		if (mc == null || mc.getWindow() == null) {
			return;
		}
		long handle = mc.getWindow().handle();
		if (handle == 0L) {
			return;
		}
		try {
			SDLVideo.SDL_FlashWindow(handle, SDLVideo.SDL_FLASH_UNTIL_FOCUSED);
		} catch (Throwable t) {
			PingOut.LOGGER.debug("Taskbar flash unsupported on this platform", t);
		}
	}

	public static void playUiSound(Minecraft mc, SoundEvent sound, float pitch, float volume) {
		if (mc != null && mc.getSoundManager() != null && sound != null) {
			mc.getSoundManager().play(SimpleSoundInstance.forUI(Holder.direct(sound), pitch, volume));
		}
	}

	public static void sendClientMessage(Minecraft mc, Component message) {
		if (mc != null && mc.player != null) {
			mc.player.sendSystemMessage(message);
		}
	}

	public static String profileName(GameProfile profile) {
		return profile != null && profile.name() != null ? profile.name() : "";
	}

	public static UUID profileId(GameProfile profile) {
		return profile != null ? profile.id() : null;
	}

	public static boolean isOutgoingDm(ChatType.Bound bound) {
		return bound != null && bound.chatType().is(ChatType.MSG_COMMAND_OUTGOING);
	}

	public static boolean isIncomingDm(ChatType.Bound bound) {
		return bound != null && bound.chatType().is(ChatType.MSG_COMMAND_INCOMING);
	}

	public static void visitComponent(Component component, BiConsumer<Style, String> consumer) {
		component.visit((style, text) -> {
			consumer.accept(style, text);
			return Optional.empty();
		}, Optional.empty(), Style.EMPTY);
	}
}
