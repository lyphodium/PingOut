package com.lyphodium.pingout;

import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import org.lwjgl.stb.STBVorbis;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.system.libc.LibCStdlib;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.SourceDataLine;
import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.ShortBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Plays built-in Minecraft ping sounds or cached custom .wav / .ogg files from config/pingout/sounds/.
 */
public final class PingOutSound {
	private static final ExecutorService AUDIO_EXECUTOR = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "PingOut-Audio");
		t.setDaemon(true);
		return t;
	});

	private record CachedAudio(Path path, long lastModified, AudioFormat format, byte[] pcm) {
	}

	private static volatile CachedAudio cached;

	private PingOutSound() {
	}

	public static Path soundsDir() {
		return PingOutPlatform.configDir().resolve(PingOut.MOD_ID).resolve("sounds");
	}

	public static void openSoundsFolder() {
		try {
			Path dir = soundsDir();
			Files.createDirectories(dir);
			PingOutPlatform.openFolder(dir);
		} catch (IOException | RuntimeException e) {
			PingOut.LOGGER.warn("Could not open sounds folder", e);
		}
	}

	/**
	 * Plays the configured ping sound for an in-game alert or a toast notification.
	 * Returns true if the OS toast sound should play (only when preset is WINDOWS_DEFAULT for a toast).
	 */
	public static boolean playForToast(PingOutConfig cfg) {
		PingOutConfig.SoundPreset preset = cfg.soundPreset;
		if (preset == PingOutConfig.SoundPreset.NONE) {
			return false;
		}
		if (preset == PingOutConfig.SoundPreset.WINDOWS_DEFAULT) {
			return true;
		}
		playPreset(preset, cfg.soundVolume / 100.0F, cfg.customSoundFile);
		return false;
	}

	public static void playInGame(PingOutConfig cfg) {
		PingOutConfig.SoundPreset preset = cfg.soundPreset;
		if (preset == PingOutConfig.SoundPreset.NONE) {
			return;
		}
		if (preset == PingOutConfig.SoundPreset.WINDOWS_DEFAULT) {
			preset = PingOutConfig.SoundPreset.NOTE_PLING;
		}
		playPreset(preset, cfg.soundVolume / 100.0F, cfg.customSoundFile);
	}

	public static void preview(PingOutConfig cfg) {
		if (cfg.soundPreset == PingOutConfig.SoundPreset.WINDOWS_DEFAULT) {
			WindowsNotifier.send(
					PingOutLang.raw("notify.pingout.test.title"),
					PingOutLang.raw("notify.pingout.sound_preview_body"),
					PingOut.MOD_NAME,
					true
			);
			return;
		}
		playPreset(cfg.soundPreset, cfg.soundVolume / 100.0F, cfg.customSoundFile);
	}

	private static void playPreset(PingOutConfig.SoundPreset preset, float volume, String customFile) {
		if (preset == PingOutConfig.SoundPreset.NONE || volume <= 0.01F) {
			return;
		}
		if (preset == PingOutConfig.SoundPreset.CUSTOM) {
			playCustomAsync(customFile, volume);
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc == null) {
			return;
		}
		SoundEvent sound = switch (preset) {
			case NOTE_PLING -> SoundEvents.NOTE_BLOCK_PLING.value();
			case NOTE_BELL -> SoundEvents.NOTE_BLOCK_BELL.value();
			case NOTE_CHIME -> SoundEvents.NOTE_BLOCK_CHIME.value();
			case XP_ORB -> SoundEvents.EXPERIENCE_ORB_PICKUP;
			case BELL_BLOCK -> SoundEvents.BELL_BLOCK;
			case AMETHYST -> SoundEvents.AMETHYST_BLOCK_CHIME;
			case ANVIL -> SoundEvents.ANVIL_LAND;
			default -> SoundEvents.NOTE_BLOCK_PLING.value();
		};
		float pitch = switch (preset) {
			case NOTE_PLING -> 1.5F;
			case NOTE_BELL, NOTE_CHIME -> 1.25F;
			case ANVIL -> 1.1F;
			default -> 1.0F;
		};
		mc.execute(() -> PingOutPlatform.playUiSound(mc, sound, pitch, volume));
	}

	private static void playCustomAsync(String fileName, float volume) {
		AUDIO_EXECUTOR.execute(() -> {
			try {
				Path target = resolveCustomFile(fileName);
				if (target == null || !Files.isRegularFile(target)) {
					playFallbackMinecraftPing(volume);
					return;
				}
				CachedAudio audio = loadOrCache(target);
				if (audio == null) {
					playFallbackMinecraftPing(volume);
					return;
				}
				playPcm(audio.format(), audio.pcm(), volume);
			} catch (Throwable t) {
				PingOut.LOGGER.warn("Failed to play custom ping sound '{}': {}", fileName, t.getMessage());
				playFallbackMinecraftPing(volume);
			}
		});
	}

	private static void playFallbackMinecraftPing(float volume) {
		Minecraft mc = Minecraft.getInstance();
		if (mc == null) {
			return;
		}
		mc.execute(() -> PingOutPlatform.playUiSound(mc, SoundEvents.NOTE_BLOCK_PLING.value(), 1.5F, volume));
	}

	private static Path resolveCustomFile(String raw) {
		if (raw == null || raw.isBlank()) {
			return null;
		}
		String trimmed = raw.trim();
		Path p = Path.of(trimmed);
		if (p.isAbsolute()) {
			return p.normalize();
		}
		return soundsDir().resolve(trimmed).normalize();
	}

	private static CachedAudio loadOrCache(Path file) throws IOException {
		long lastMod = Files.getLastModifiedTime(file).toMillis();
		CachedAudio cur = cached;
		if (cur != null && cur.path().equals(file) && cur.lastModified() == lastMod) {
			return cur;
		}
		String lower = file.getFileName().toString().toLowerCase(Locale.ROOT);
		CachedAudio loaded = lower.endsWith(".ogg") ? decodeOgg(file, lastMod) : decodeWav(file, lastMod);
		if (loaded != null) {
			cached = loaded;
		}
		return loaded;
	}

	private static CachedAudio decodeWav(Path file, long lastMod) {
		try (InputStream raw = new BufferedInputStream(Files.newInputStream(file));
			 AudioInputStream ais = AudioSystem.getAudioInputStream(raw)) {
			AudioFormat src = ais.getFormat();
			AudioFormat target = new AudioFormat(
					AudioFormat.Encoding.PCM_SIGNED,
					src.getSampleRate(),
					16,
					src.getChannels(),
					src.getChannels() * 2,
					src.getSampleRate(),
					false
			);
			try (AudioInputStream decoded = AudioSystem.getAudioInputStream(target, ais)) {
				byte[] pcm = decoded.readAllBytes();
				return new CachedAudio(file, lastMod, target, pcm);
			}
		} catch (Exception e) {
			PingOut.LOGGER.warn("Could not decode audio file {}: {}", file.getFileName(), e.getMessage());
			return null;
		}
	}

	private static CachedAudio decodeOgg(Path file, long lastMod) throws IOException {
		byte[] bytes = Files.readAllBytes(file);
		ByteBuffer encoded = MemoryUtil.memAlloc(bytes.length);
		try (MemoryStack stack = MemoryStack.stackPush()) {
			encoded.put(bytes).flip();
			IntBuffer channelsBuf = stack.mallocInt(1);
			IntBuffer sampleRateBuf = stack.mallocInt(1);
			ShortBuffer samples = STBVorbis.stb_vorbis_decode_memory(encoded, channelsBuf, sampleRateBuf);
			if (samples == null) {
				PingOut.LOGGER.warn("Could not decode OGG file {}", file.getFileName());
				return null;
			}
			try {
				int channels = channelsBuf.get(0);
				int sampleRate = sampleRateBuf.get(0);
				int shortCount = samples.remaining();
				byte[] pcm = new byte[shortCount * 2];
				for (int i = 0; i < shortCount; i++) {
					short s = samples.get(i);
					pcm[i * 2] = (byte) (s & 0xFF);
					pcm[i * 2 + 1] = (byte) ((s >>> 8) & 0xFF);
				}
				AudioFormat fmt = new AudioFormat(sampleRate, 16, channels, true, false);
				return new CachedAudio(file, lastMod, fmt, pcm);
			} finally {
				LibCStdlib.free(samples);
			}
		} finally {
			MemoryUtil.memFree(encoded);
		}
	}

	private static void playPcm(AudioFormat format, byte[] pcm, float volume) throws Exception {
		DataLine.Info info = new DataLine.Info(SourceDataLine.class, format);
		try (SourceDataLine line = (SourceDataLine) AudioSystem.getLine(info)) {
			line.open(format);
			line.start();
			if (volume >= 0.99F) {
				line.write(pcm, 0, pcm.length);
			} else {
				byte[] scaled = new byte[pcm.length];
				for (int i = 0; i + 1 < pcm.length; i += 2) {
					short sample = (short) ((pcm[i] & 0xFF) | (pcm[i + 1] << 8));
					int adj = Math.round(sample * volume);
					if (adj > Short.MAX_VALUE) adj = Short.MAX_VALUE;
					else if (adj < Short.MIN_VALUE) adj = Short.MIN_VALUE;
					scaled[i] = (byte) (adj & 0xFF);
					scaled[i + 1] = (byte) ((adj >>> 8) & 0xFF);
				}
				line.write(scaled, 0, scaled.length);
			}
			line.drain();
		}
	}
}
