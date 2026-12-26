package com.lyphodium.pingout;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class PingOutConfig {
	public enum SoundPreset {
		NOTE_PLING,
		NOTE_BELL,
		NOTE_CHIME,
		XP_ORB,
		BELL_BLOCK,
		AMETHYST,
		ANVIL,
		WINDOWS_DEFAULT,
		CUSTOM,
		NONE
	}

	public static final int DEFAULT_HIGHLIGHT_COLOR = 0xFFE04B;

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final String FILE_NAME = "pingout.json";

	// General tab
	public boolean enabled = true;
	public boolean onlyWhenUnfocused = true;
	public boolean flashTaskbar = true;
	public int cooldownSeconds = 5;

	public boolean notifyMentions = true;
	public boolean notifyDirectMessages = true;
	public boolean notifyDamage = true;
	public boolean notifyDisconnect = true;

	public boolean includeMessagePreview = true;
	public boolean triggerOnSelf = false;

	// Sound & Chat tab
	public SoundPreset soundPreset = SoundPreset.NOTE_PLING;
	public boolean inGameSound = true;
	public int soundVolume = 80;
	public String customSoundFile = "";

	public boolean highlightMentions = true;
	public int highlightColor = DEFAULT_HIGHLIGHT_COLOR;
	public String customKeywords = "";

	public static Path path() {
		return PingOutPlatform.configDir().resolve(FILE_NAME);
	}

	public static PingOutConfig load() {
		Path file = path();
		if (!Files.exists(file)) {
			PingOutConfig fresh = new PingOutConfig();
			fresh.save();
			return fresh;
		}
		try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
			PingOutConfig loaded = GSON.fromJson(reader, PingOutConfig.class);
			if (loaded == null) {
				return new PingOutConfig();
			}
			loaded.sanitize();
			return loaded;
		} catch (IOException | JsonParseException e) {
			PingOut.LOGGER.warn("Failed to read {}, using defaults", file, e);
			return new PingOutConfig();
		}
	}

	public void sanitize() {
		if (cooldownSeconds < 0) {
			cooldownSeconds = 0;
		} else if (cooldownSeconds > 30) {
			cooldownSeconds = 30;
		}
		if (soundVolume < 10) {
			soundVolume = 10;
		} else if (soundVolume > 100) {
			soundVolume = 100;
		}
		if (soundPreset == null) {
			soundPreset = SoundPreset.NOTE_PLING;
		}
		if (customSoundFile == null) {
			customSoundFile = "";
		}
		if (customKeywords == null) {
			customKeywords = "";
		}
		highlightColor &= 0x00FFFFFF;
	}

	public void save() {
		sanitize();
		Path file = path();
		try {
			Files.createDirectories(file.getParent());
			try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
				GSON.toJson(this, writer);
			}
		} catch (IOException e) {
			PingOut.LOGGER.warn("Failed to save {}", file, e);
		}
	}
}
