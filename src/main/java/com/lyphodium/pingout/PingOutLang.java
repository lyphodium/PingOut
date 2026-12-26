package com.lyphodium.pingout;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Loads PingOut translations directly from bundled JSON so UI strings and notifications work
 * identically with or without Fabric API's resource loader installed.
 */
public final class PingOutLang {
	private static final Gson GSON = new Gson();
	private static final Type MAP_TYPE = new TypeToken<Map<String, String>>() {}.getType();

	private static String loadedLang;
	private static Map<String, String> fallback = Map.of();
	private static Map<String, String> active = Map.of();

	private PingOutLang() {
	}

	public static MutableComponent text(String key, Object... args) {
		return Component.literal(raw(key, args));
	}

	public static String raw(String key, Object... args) {
		ensureLoaded();
		String pattern = active.getOrDefault(key, fallback.get(key));
		if (pattern == null) {
			return key;
		}
		if (args.length == 0) {
			return pattern;
		}
		try {
			return String.format(pattern, args);
		} catch (RuntimeException ignored) {
			return pattern;
		}
	}

	private static void ensureLoaded() {
		if (fallback.isEmpty()) {
			fallback = readLang("en_us");
		}
		Minecraft mc = Minecraft.getInstance();
		String current = (mc != null && mc.options != null && mc.options.languageCode != null)
				? mc.options.languageCode
				: "en_us";
		if (current.equals(loadedLang)) {
			return;
		}
		loadedLang = current;
		active = "en_us".equals(current) ? fallback : readLang(current);
		if (active.isEmpty()) {
			active = fallback;
		}
	}

	private static Map<String, String> readLang(String code) {
		String path = "/assets/" + PingOut.MOD_ID + "/lang/" + code + ".json";
		try (InputStream stream = PingOutLang.class.getResourceAsStream(path)) {
			if (stream == null) {
				return Map.of();
			}
			try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
				Map<String, String> parsed = GSON.fromJson(reader, MAP_TYPE);
				return parsed != null ? parsed : Map.of();
			}
		} catch (IOException | RuntimeException e) {
			PingOut.LOGGER.warn("Failed to read lang file {}", path, e);
			return Map.of();
		}
	}
}
