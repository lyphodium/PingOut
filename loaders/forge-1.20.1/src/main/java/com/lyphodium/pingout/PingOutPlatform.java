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
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraft.Util;
import org.lwjgl.glfw.GLFW;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;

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
		Util.getPlatform().openFile(path.toFile());
	}

	public static Screen currentScreen(Minecraft mc) {
		return mc.screen;
	}

	public static void setScreen(Minecraft mc, Screen screen) {
		mc.setScreen(screen);
	}

	public static boolean isUnfocused(Minecraft mc) {
		if (mc == null || mc.getWindow() == null) {
			return false;
		}
		long handle = mc.getWindow().getWindow();
		boolean iconified = handle != 0L && GLFW.glfwGetWindowAttrib(handle, GLFW.GLFW_ICONIFIED) == GLFW.GLFW_TRUE;
		return !mc.isWindowActive() || iconified;
	}

	public static void flashTaskbar(Minecraft mc) {
		if (mc == null || mc.getWindow() == null) {
			return;
		}
		long handle = mc.getWindow().getWindow();
		if (handle == 0L) {
			return;
		}
		try {
			GLFW.glfwRequestWindowAttention(handle);
		} catch (Throwable t) {
			PingOut.LOGGER.debug("Taskbar flash unsupported on this platform", t);
		}
	}

	public static void playUiSound(Minecraft mc, SoundEvent sound, float pitch, float volume) {
		if (mc != null && mc.getSoundManager() != null && sound != null) {
			mc.getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));
		}
	}

	public static void sendClientMessage(Minecraft mc, Component message) {
		if (mc != null && mc.player != null) {
			mc.player.displayClientMessage(message, false);
		}
	}

	public static String profileName(GameProfile profile) {
		return profile != null && profile.getName() != null ? profile.getName() : "";
	}

	public static UUID profileId(GameProfile profile) {
		return profile != null ? profile.getId() : null;
	}

	private static boolean isChatType(ChatType.Bound bound, ResourceKey<ChatType> key) {
		if (bound == null) {
			return false;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.level == null) {
			return false;
		}
		ChatType actual = bound.chatType();
		ChatType expected = mc.level.registryAccess().registryOrThrow(Registries.CHAT_TYPE).get(key);
		return actual != null && actual.equals(expected);
	}

	public static boolean isOutgoingDm(ChatType.Bound bound) {
		return isChatType(bound, ChatType.MSG_COMMAND_OUTGOING);
	}

	public static boolean isIncomingDm(ChatType.Bound bound) {
		return isChatType(bound, ChatType.MSG_COMMAND_INCOMING);
	}

	public static void visitComponent(Component component, BiConsumer<Style, String> consumer) {
		component.visit((style, text) -> {
			consumer.accept(style, text);
			return Optional.empty();
		}, Style.EMPTY);
	}
}
