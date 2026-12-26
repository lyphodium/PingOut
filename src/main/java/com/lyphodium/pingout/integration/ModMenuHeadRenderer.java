package com.lyphodium.pingout.integration;

import com.lyphodium.pingout.PingOut;
import com.lyphodium.pingout.PingOutLang;
import com.lyphodium.pingout.PingOutPlatform;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureHandle;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.io.IOException;
import java.io.InputStream;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.URI;
import java.util.List;
import java.util.Optional;

public final class ModMenuHeadRenderer {
	private static final String HEAD_RESOURCE = "/assets/pingout/textures/gui/lyphodium_head.png";
	public static final Identifier HEAD_TEXTURE = Identifier.fromNamespaceAndPath(PingOut.MOD_ID, "lyphodium_head");
	private static final URI AUTHOR_URI = URI.create(PingOut.GITHUB_URL);

	private static final int HEAD_SIZE = 10;
	private static final int RIGHT_PANE_OFFSET_X = 36;
	private static final int AUTHOR_BASE_Y = 50;
	private static final int LINK_COLOR = 0xFFFFC15E;
	private static final long HOVER_FRESH_NS = 250_000_000L;
	private static final boolean HAS_MODMENU = PingOutPlatform.isModLoaded("modmenu");

	private static boolean reflectionInit;
	private static boolean reflectionAvailable;
	private static Field rightPaneXField;
	private static Method getSelectedEntryMethod;
	private static Method getModMethod;
	private static Method getIdMethod;

	private static boolean headAttempted;
	private static boolean headReady;

	private static WeakReference<Object> lastModsScreen = new WeakReference<>(null);
	private static boolean lastAuthorHovered;
	private static long lastHoverNs;

	private ModMenuHeadRenderer() {
	}

	public static void renderAuthorHead(Object modsScreen, GuiGraphicsExtractor graphics) {
		lastAuthorHovered = false;
		if (!ensureReflection(modsScreen.getClass())) {
			return;
		}
		try {
			Object entry = getSelectedEntryMethod.invoke(modsScreen);
			if (entry == null) {
				return;
			}
			Object mod = getModMethod.invoke(entry);
			if (mod == null) {
				return;
			}
			String modId = (String) getIdMethod.invoke(mod);
			if (!PingOut.MOD_ID.equals(modId)) {
				return;
			}
			if (!ensureHeadTexture()) {
				return;
			}

			int rightPaneX = rightPaneXField.getInt(modsScreen);
			Font font = Minecraft.getInstance().font;
			String authorLine = I18n.get("modmenu.authorPrefix", PingOut.AUTHOR);
			int authorPos = authorLine.indexOf(PingOut.AUTHOR);
			String prefix = authorPos >= 0 ? authorLine.substring(0, authorPos) : "";
			int nickX = rightPaneX + RIGHT_PANE_OFFSET_X + font.width(prefix);
			int nickW = font.width(PingOut.AUTHOR);
			int authorY = AUTHOR_BASE_Y + font.lineHeight * 2;
			int headX = rightPaneX + RIGHT_PANE_OFFSET_X + font.width(authorLine) + 4;
			int headY = authorY - 1;

			graphics.blit(
					GuiPipeline.TEXTURED,
					HEAD_TEXTURE,
					headX,
					headY,
					0.0F,
					0.0F,
					HEAD_SIZE,
					HEAD_SIZE,
					HEAD_SIZE,
					HEAD_SIZE,
					-1
			);

			int mouseX = graphics.mouseX();
			int mouseY = graphics.mouseY();
			boolean hovered = mouseX >= nickX - 1
					&& mouseX < headX + HEAD_SIZE + 1
					&& mouseY >= headY - 1
					&& mouseY < Math.max(headY + HEAD_SIZE, authorY + font.lineHeight) + 1;

			if (hovered) {
				lastModsScreen = new WeakReference<>(modsScreen);
				lastAuthorHovered = true;
				lastHoverNs = System.nanoTime();

				graphics.fill(nickX, authorY + font.lineHeight, nickX + nickW, authorY + font.lineHeight + 1, LINK_COLOR);
				graphics.requestCursor(CursorTypes.POINTING_HAND);
				graphics.setTooltipForNextFrame(
						font,
						List.of(
								PingOutLang.text("tooltip.pingout.author_link"),
								Component.literal("github.com/" + PingOut.AUTHOR + " • " + PingOut.TEAM)
										.withStyle(ChatFormatting.GRAY)
						),
						Optional.empty(),
						mouseX,
						mouseY
				);
			}
		} catch (Throwable t) {
			PingOut.LOGGER.warn("Disabling Mod Menu author avatar after error", t);
			reflectionAvailable = false;
		}
	}

	public static boolean handleAuthorClick() {
		if (!HAS_MODMENU || !lastAuthorHovered) {
			return false;
		}
		if (System.nanoTime() - lastHoverNs > HOVER_FRESH_NS) {
			lastAuthorHovered = false;
			return false;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.gui == null) {
			return false;
		}
		Screen current = mc.gui.screen();
		if (current == null || current != lastModsScreen.get()) {
			lastAuthorHovered = false;
			return false;
		}
		lastAuthorHovered = false;
		ConfirmLinkScreen.confirmLinkNow(current, AUTHOR_URI);
		return true;
	}

	public static boolean ensureHeadTexture() {
		if (!headAttempted) {
			headAttempted = true;
			headReady = registerExternalTexture(HEAD_RESOURCE, HEAD_TEXTURE, "author avatar");
		}
		return headReady;
	}

	private static boolean registerExternalTexture(String resourcePath, Identifier id, String label) {
		try (InputStream stream = ModMenuHeadRenderer.class.getResourceAsStream(resourcePath)) {
			if (stream == null) {
				PingOut.LOGGER.warn("Missing {} resource {}", label, resourcePath);
				return false;
			}
			try (NativeImage image = NativeImage.read(stream)) {
				TextureResources resources = TextureResources.from2dImage(id::toString, image);
				Minecraft.getInstance().getTextureManager().registerProvider(
						id,
						new ExternalTextureProvider(resources) {
							@Override
							public void releaseTexture(TextureHandle handle) {
								if (handle instanceof TextureResources res) {
									res.close();
								}
							}
						}
				);
				return true;
			}
		} catch (IOException | RuntimeException e) {
			PingOut.LOGGER.warn("Failed to register {} texture", label, e);
			return false;
		}
	}

	private static boolean ensureReflection(Class<?> screenClass) {
		if (reflectionInit) {
			return reflectionAvailable;
		}
		reflectionInit = true;
		try {
			rightPaneXField = screenClass.getDeclaredField("rightPaneX");
			rightPaneXField.setAccessible(true);
			getSelectedEntryMethod = screenClass.getMethod("getSelectedEntry");
			Class<?> entryClass = Class.forName("com.terraformersmc.modmenu.gui.widget.entries.ModListEntry");
			getModMethod = entryClass.getMethod("getMod");
			Class<?> modClass = Class.forName("com.terraformersmc.modmenu.util.mod.Mod");
			getIdMethod = modClass.getMethod("getId");
			reflectionAvailable = true;
		} catch (Throwable t) {
			PingOut.LOGGER.warn("Mod Menu layout changed; author avatar disabled", t);
			reflectionAvailable = false;
		}
		return reflectionAvailable;
	}
}
