package com.lyphodium.pingout;

import com.mojang.authlib.GameProfile;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.PlayerChatMessage;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.game.ClientboundDamageEventPacket;
import net.minecraft.network.protocol.game.ClientboundSetHealthPacket;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Central event router with zero-allocation fast paths, in-game sound chimes,
 * native Windows toast alerts, taskbar flashing, and /pingout test commands.
 */
public final class PingOutController {
	public enum EventKind {
		MENTION,
		DIRECT_MESSAGE,
		DAMAGE,
		DEATH,
		DISCONNECT,
		TEST
	}

	private static final long JOIN_GRACE_MS = 2500L;
	private static final long INTENTIONAL_DISCONNECT_WINDOW_MS = 5000L;
	private static final long DAMAGE_SOURCE_TTL_MS = 1200L;

	private static final Map<EventKind, Long> LAST_TOAST = new EnumMap<>(EventKind.class);
	private static final Map<EventKind, Long> LAST_SOUND = new EnumMap<>(EventKind.class);

	private static final ScheduledExecutorService TIMER = Executors.newSingleThreadScheduledExecutor(r -> {
		Thread t = new Thread(r, "PingOut-Timer");
		t.setDaemon(true);
		return t;
	});

	private static float lastHealth = Float.NaN;
	private static long joinGraceUntilMs;
	private static long intentionalDisconnectAtMs;
	private static boolean disconnectNotified;
	private static boolean deathNotified;
	private static String lastDamageSource = "";
	private static long lastDamageSourceAtMs;
	private static String cachedServerName = "";

	private PingOutController() {
	}

	public static void onLoginOrRespawn(boolean isRespawn) {
		lastHealth = Float.NaN;
		deathNotified = false;
		lastDamageSource = "";
		lastDamageSourceAtMs = 0L;
		joinGraceUntilMs = System.currentTimeMillis() + JOIN_GRACE_MS;
		if (!isRespawn) {
			disconnectNotified = false;
			intentionalDisconnectAtMs = 0L;
			updateCachedServerName();
		}
	}

	public static void onIntentionalDisconnect() {
		intentionalDisconnectAtMs = System.currentTimeMillis();
	}

	public static boolean handleClientCommand(String rawCommand) {
		if (rawCommand == null) {
			return false;
		}
		String cmd = rawCommand.trim();
		if (cmd.startsWith("/")) {
			cmd = cmd.substring(1).trim();
		}
		if (!cmd.equalsIgnoreCase("pingout") && !cmd.toLowerCase(Locale.ROOT).startsWith("pingout ")) {
			return false;
		}
		String[] parts = cmd.split("\\s+");
		Minecraft mc = Minecraft.getInstance();
		if (parts.length == 1 || parts[1].equalsIgnoreCase("help")) {
			printClientMessage(mc, PingOutLang.raw("cmd.pingout.help"));
			return true;
		}
		if (parts[1].equalsIgnoreCase("sound")) {
			PingOutSound.preview(PingOut.config());
			printClientMessage(mc, PingOutLang.raw("cmd.pingout.sound_played"));
			return true;
		}
		if (parts[1].equalsIgnoreCase("test")) {
			String kind = parts.length >= 3 ? parts[2].toLowerCase(Locale.ROOT) : "default";
			if ("now".equals(kind)) {
				sendTestNotification();
				printClientMessage(mc, PingOutLang.raw("cmd.pingout.sent"));
			} else {
				scheduleDelayedTest(kind, 3);
				printClientMessage(mc, PingOutLang.raw("cmd.pingout.countdown", 3));
			}
			return true;
		}
		printClientMessage(mc, PingOutLang.raw("cmd.pingout.help"));
		return true;
	}

	public static void scheduleDelayedTest(String kind, int delaySeconds) {
		int secs = Math.max(1, Math.min(10, delaySeconds));
		TIMER.schedule(() -> {
			Minecraft mc = Minecraft.getInstance();
			if (mc == null) {
				return;
			}
			mc.execute(() -> fireSample(mc, kind));
		}, secs, TimeUnit.SECONDS);
	}

	private static void fireSample(Minecraft mc, String kind) {
		PingOutConfig cfg = PingOut.config();
		String attr = cachedServerName.isEmpty() ? PingOut.MOD_NAME : cachedServerName;
		String title;
		String body;
		switch (kind) {
			case "mention" -> {
				title = PingOutLang.raw("notify.pingout.mention.title_from", "Alex");
				body = cfg.includeMessagePreview
						? "hey " + localPlayerNameOrDefault(mc) + ", are you afk at the farm?"
						: PingOutLang.raw("notify.pingout.mention.body_hidden");
			}
			case "dm" -> {
				title = cfg.includeMessagePreview
						? PingOutLang.raw("notify.pingout.dm.title_from", "Alex")
						: PingOutLang.raw("notify.pingout.dm.title");
				body = cfg.includeMessagePreview
						? "check your storage chest!"
						: PingOutLang.raw("notify.pingout.dm.body_hidden");
			}
			case "damage" -> {
				title = PingOutLang.raw("notify.pingout.damage.title");
				body = PingOutLang.raw("notify.pingout.damage.body_source", PingOutLang.raw("damage.pingout.thorns"), "3", "7", "10");
			}
			case "death" -> {
				title = PingOutLang.raw("notify.pingout.death.title");
				body = PingOutLang.raw("notify.pingout.death.body_default");
			}
			case "disconnect" -> {
				title = PingOutLang.raw("notify.pingout.disconnect.title");
				body = cfg.includeMessagePreview
						? "You were kicked for being AFK too long!"
						: PingOutLang.raw("notify.pingout.disconnect.body_hidden");
			}
			default -> {
				title = PingOutLang.raw("notify.pingout.test.title");
				body = PingOutLang.raw("notify.pingout.test.body");
				attr = PingOut.MOD_NAME;
			}
		}
		boolean osSound = PingOutSound.playForToast(cfg);
		WindowsNotifier.send(title, body, attr, osSound);
		if (cfg.flashTaskbar && PingOutPlatform.isUnfocused(mc)) {
			PingOutPlatform.flashTaskbar(mc);
		}
	}

	public static void onPlayerChat(PlayerChatMessage message, GameProfile profile, ChatType.Bound bound) {
		PingOutConfig cfg = PingOut.config();
		if (!cfg.enabled || message == null || bound == null) {
			return;
		}
		if (!cfg.notifyMentions && !cfg.notifyDirectMessages && !cfg.inGameSound) {
			return;
		}
		if (PingOutPlatform.isOutgoingDm(bound)) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc == null) {
			return;
		}
		if (!cfg.triggerOnSelf && isSelfProfile(mc, profile, message.sender())) {
			return;
		}

		boolean incomingDm = PingOutPlatform.isIncomingDm(bound);
		if (!incomingDm && !cfg.notifyMentions && !cfg.inGameSound) {
			return;
		}
		String pName = PingOutPlatform.profileName(profile);
		String sender = !pName.isEmpty() ? pName : bound.name().getString();
		String body = extractBody(message.decoratedContent());
		if (incomingDm) {
			handleDirectMessage(mc, sender, body);
		} else {
			checkMention(mc, sender, body);
		}
	}

	public static void onDisguisedChat(Component message, ChatType.Bound bound) {
		PingOutConfig cfg = PingOut.config();
		if (!cfg.enabled || message == null || bound == null) {
			return;
		}
		if (!cfg.notifyMentions && !cfg.notifyDirectMessages && !cfg.inGameSound) {
			return;
		}
		if (PingOutPlatform.isOutgoingDm(bound)) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc == null) {
			return;
		}
		String localName = localPlayerName(mc);
		String sender = bound.name() != null ? PingOutMatcher.cleanText(bound.name().getString()) : "";
		if (!cfg.triggerOnSelf && !sender.isEmpty() && PingOutMatcher.isSelfName(sender, localName)) {
			return;
		}
		String body = extractBody(message);
		if (PingOutPlatform.isIncomingDm(bound)) {
			handleDirectMessage(mc, sender, body);
		} else {
			checkMention(mc, sender, body);
		}
	}

	public static void onSystemChat(Component message, boolean overlay) {
		PingOutConfig cfg = PingOut.config();
		if (!cfg.enabled || overlay || message == null) {
			return;
		}
		if (!cfg.notifyMentions && !cfg.notifyDirectMessages && !cfg.inGameSound) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc == null) {
			return;
		}
		String localName = localPlayerName(mc);

		if (message.getContents() instanceof TranslatableContents translatable) {
			String key = translatable.getKey();
			if ("commands.message.display.outgoing".equals(key)) {
				return;
			}
			if ("commands.message.display.incoming".equals(key)) {
				Object[] args = translatable.getArgs();
				String sender = args.length > 0 ? componentOrString(args[0]) : "";
				String body = args.length > 1 ? componentOrString(args[1]) : extractBody(message);
				handleDirectMessage(mc, sender, body);
				return;
			}
		}

		String fullText = extractBody(message);
		if (fullText.isEmpty()) {
			return;
		}

		Optional<PingOutMatcher.DirectMessage> dm = PingOutMatcher.matchDirectMessage(fullText, localName);
		if (dm.isPresent()) {
			PingOutMatcher.DirectMessage match = dm.get();
			handleDirectMessage(mc, match.sender(), match.body());
			return;
		}

		String bodyToCheck = cfg.triggerOnSelf ? fullText : PingOutMatcher.stripSenderIfSelf(fullText, localName);
		if (bodyToCheck == null) {
			return;
		}
		checkMention(mc, "", bodyToCheck);
	}

	public static void onDamageEvent(ClientboundDamageEventPacket packet) {
		PingOutConfig cfg = PingOut.config();
		if (!cfg.enabled || !cfg.notifyDamage || packet == null) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.player == null || mc.level == null) {
			return;
		}
		if (packet.entityId() != mc.player.getId()) {
			return;
		}
		try {
			DamageSource source = packet.getSource(mc.level);
			Entity causing = source.getEntity();
			if (causing == null) {
				causing = source.getDirectEntity();
			}
			if (causing != null && causing.getId() != mc.player.getId()) {
				lastDamageSource = PingOutMatcher.cleanText(causing.getDisplayName().getString());
			} else {
				lastDamageSource = formatDamageMsgId(source.getMsgId());
			}
			lastDamageSourceAtMs = System.currentTimeMillis();
		} catch (RuntimeException ignored) {
			lastDamageSource = "";
		}
	}

	public static void onSetHealth(ClientboundSetHealthPacket packet) {
		if (packet == null) {
			return;
		}
		float newHealth = packet.getHealth();
		float prevHealth = lastHealth;
		lastHealth = newHealth;

		PingOutConfig cfg = PingOut.config();
		if (!cfg.enabled || !cfg.notifyDamage) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.player == null) {
			return;
		}
		if (mc.player.isCreative() || mc.player.isSpectator()) {
			return;
		}
		if (!Float.isFinite(prevHealth) || System.currentTimeMillis() < joinGraceUntilMs) {
			return;
		}
		if (newHealth >= prevHealth - 0.01F) {
			return;
		}
		if (newHealth <= 0.0F) {
			if (!deathNotified) {
				notifyDeath(mc, "");
			}
			return;
		}

		if (!canSendToast(mc, EventKind.DAMAGE, false)) {
			return;
		}

		float lostHearts = (prevHealth - newHealth) / 2.0F;
		float hpHearts = newHealth / 2.0F;
		float maxHearts = Math.max(1.0F, mc.player.getMaxHealth() / 2.0F);
		String source = recentDamageSource();

		String title = PingOutLang.raw("notify.pingout.damage.title");
		String body = source.isEmpty()
				? PingOutLang.raw("notify.pingout.damage.body", fmt(lostHearts), fmt(hpHearts), fmt(maxHearts))
				: PingOutLang.raw("notify.pingout.damage.body_source", source, fmt(lostHearts), fmt(hpHearts), fmt(maxHearts));
		dispatchToast(mc, EventKind.DAMAGE, title, body);
	}

	public static void onCombatKill(int playerId, Component rawMessage) {
		PingOutConfig cfg = PingOut.config();
		if (!cfg.enabled || !cfg.notifyDamage) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.player == null || playerId != mc.player.getId()) {
			return;
		}
		String message = rawMessage != null ? extractBody(rawMessage) : "";
		notifyDeath(mc, message);
	}

	public static void onServerDisconnect(Component reason, boolean isTransferring) {
		PingOutConfig cfg = PingOut.config();
		if (!cfg.enabled || !cfg.notifyDisconnect || isTransferring || disconnectNotified) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.isLocalServer()) {
			return;
		}
		if (System.currentTimeMillis() - intentionalDisconnectAtMs < INTENTIONAL_DISCONNECT_WINDOW_MS) {
			return;
		}
		updateCachedServerName();
		if (!canSendToast(mc, EventKind.DISCONNECT, true)) {
			return;
		}
		disconnectNotified = true;
		String cleanReason = reason != null ? extractBody(reason) : "";
		String title = PingOutLang.raw("notify.pingout.disconnect.title");
		String body = (!cfg.includeMessagePreview || cleanReason.isEmpty())
				? PingOutLang.raw("notify.pingout.disconnect.body_hidden")
				: cleanReason;
		dispatchToast(mc, EventKind.DISCONNECT, title, body);
	}

	public static void sendTestNotification() {
		Minecraft mc = Minecraft.getInstance();
		if (mc != null) {
			fireSample(mc, "default");
		} else {
			PingOutConfig cfg = PingOut.config();
			boolean osSound = PingOutSound.playForToast(cfg);
			WindowsNotifier.send(
					PingOutLang.raw("notify.pingout.test.title"),
					PingOutLang.raw("notify.pingout.test.body"),
					PingOut.MOD_NAME,
					osSound
			);
		}
	}

	private static void handleDirectMessage(Minecraft mc, String sender, String body) {
		PingOutConfig cfg = PingOut.config();
		if (!cfg.notifyDirectMessages) {
			return;
		}
		if (canSendToast(mc, EventKind.DIRECT_MESSAGE, false)) {
			String cleanSender = PingOutMatcher.cleanText(sender);
			String title = (!cfg.includeMessagePreview || cleanSender.isEmpty())
					? PingOutLang.raw("notify.pingout.dm.title")
					: PingOutLang.raw("notify.pingout.dm.title_from", cleanSender);
			String finalBody = (!cfg.includeMessagePreview || body == null || body.isEmpty())
					? PingOutLang.raw("notify.pingout.dm.body_hidden")
					: body;
			dispatchToast(mc, EventKind.DIRECT_MESSAGE, title, finalBody);
		} else if (cfg.inGameSound && canPlayInGameSound(EventKind.DIRECT_MESSAGE)) {
			LAST_SOUND.put(EventKind.DIRECT_MESSAGE, System.currentTimeMillis());
			PingOutSound.playInGame(cfg);
		}
	}

	private static void checkMention(Minecraft mc, String sender, String body) {
		PingOutConfig cfg = PingOut.config();
		if (!cfg.notifyMentions && !cfg.inGameSound) {
			return;
		}
		String trigger = PingOutMatcher.findMentionTrigger(body, localPlayerName(mc), cfg.customKeywords);
		if (trigger == null) {
			return;
		}
		if (cfg.notifyMentions && canSendToast(mc, EventKind.MENTION, false)) {
			String cleanSender = PingOutMatcher.cleanText(sender);
			String title = (!cfg.includeMessagePreview || cleanSender.isEmpty())
					? PingOutLang.raw("notify.pingout.mention.title")
					: PingOutLang.raw("notify.pingout.mention.title_from", cleanSender);
			String finalBody = (!cfg.includeMessagePreview || body == null || body.isEmpty())
					? PingOutLang.raw("notify.pingout.mention.body_hidden")
					: body;
			dispatchToast(mc, EventKind.MENTION, title, finalBody);
		} else if (cfg.inGameSound && canPlayInGameSound(EventKind.MENTION)) {
			LAST_SOUND.put(EventKind.MENTION, System.currentTimeMillis());
			PingOutSound.playInGame(cfg);
		}
	}

	private static void notifyDeath(Minecraft mc, String deathMessage) {
		if (deathNotified) {
			return;
		}
		PingOutConfig cfg = PingOut.config();
		if (!cfg.notifyDamage || !canSendToast(mc, EventKind.DEATH, true)) {
			return;
		}
		deathNotified = true;
		String title = PingOutLang.raw("notify.pingout.death.title");
		String body = (deathMessage == null || deathMessage.isEmpty() || !cfg.includeMessagePreview)
				? PingOutLang.raw("notify.pingout.death.body_default")
				: deathMessage;
		dispatchToast(mc, EventKind.DEATH, title, body);
	}

	private static boolean canSendToast(Minecraft mc, EventKind kind, boolean ignoreCooldown) {
		PingOutConfig cfg = PingOut.config();
		if (!cfg.enabled) {
			return false;
		}
		if (cfg.onlyWhenUnfocused && !PingOutPlatform.isUnfocused(mc)) {
			return false;
		}
		if (!ignoreCooldown && cfg.cooldownSeconds > 0) {
			long now = System.currentTimeMillis();
			long last = LAST_TOAST.getOrDefault(kind, 0L);
			if (now - last < cfg.cooldownSeconds * 1000L) {
				return false;
			}
		}
		return true;
	}

	private static boolean canPlayInGameSound(EventKind kind) {
		PingOutConfig cfg = PingOut.config();
		if (!cfg.enabled || !cfg.inGameSound) {
			return false;
		}
		long cooldownMs = Math.max(1000L, cfg.cooldownSeconds * 1000L);
		long now = System.currentTimeMillis();
		long last = LAST_SOUND.getOrDefault(kind, 0L);
		return now - last >= cooldownMs;
	}

	private static void dispatchToast(Minecraft mc, EventKind kind, String title, String body) {
		long now = System.currentTimeMillis();
		LAST_TOAST.put(kind, now);
		LAST_SOUND.put(kind, now);
		updateCachedServerName();
		String attr = cachedServerName.isEmpty() ? PingOut.MOD_NAME : cachedServerName;
		PingOutConfig cfg = PingOut.config();
		boolean osSound = PingOutSound.playForToast(cfg);
		WindowsNotifier.send(title, body, attr, osSound);
		if (cfg.flashTaskbar && PingOutPlatform.isUnfocused(mc)) {
			PingOutPlatform.flashTaskbar(mc);
		}
	}

	private static void updateCachedServerName() {
		Minecraft mc = Minecraft.getInstance();
		if (mc == null) {
			return;
		}
		ServerData data = mc.getCurrentServer();
		if (data != null) {
			if (data.name != null && !data.name.isBlank()) {
				cachedServerName = data.name.trim();
			} else if (data.ip != null && !data.ip.isBlank()) {
				cachedServerName = data.ip.trim();
			}
		} else if (mc.isLocalServer()) {
			cachedServerName = PingOutLang.raw("notify.pingout.singleplayer");
		}
	}

	private static void printClientMessage(Minecraft mc, String message) {
		if (mc != null && mc.player != null) {
			PingOutHighlighter.runSuppressed(() -> PingOutPlatform.sendClientMessage(
					mc,
					Component.literal("[PingOut] ").withStyle(ChatFormatting.GOLD)
							.append(Component.literal(message).withStyle(ChatFormatting.WHITE))
			));
		}
	}

	private static String recentDamageSource() {
		if (System.currentTimeMillis() - lastDamageSourceAtMs > DAMAGE_SOURCE_TTL_MS) {
			return "";
		}
		return lastDamageSource == null ? "" : lastDamageSource;
	}

	private static String formatDamageMsgId(String msgId) {
		if (msgId == null || msgId.isBlank()) {
			return "";
		}
		return switch (msgId) {
			case "inFire", "onFire", "lava", "hotFloor", "campfire" -> PingOutLang.raw("damage.pingout.fire");
			case "fall", "stalagmite" -> PingOutLang.raw("damage.pingout.fall");
			case "drown" -> PingOutLang.raw("damage.pingout.drown");
			case "starve" -> PingOutLang.raw("damage.pingout.starve");
			case "inWall", "cramming" -> PingOutLang.raw("damage.pingout.suffocation");
			case "magic", "indirectMagic", "wither", "poison" -> PingOutLang.raw("damage.pingout.effect");
			case "cactus", "sweetBerryBush", "thorns" -> PingOutLang.raw("damage.pingout.thorns");
			case "outOfWorld" -> PingOutLang.raw("damage.pingout.void");
			case "lightningBolt" -> PingOutLang.raw("damage.pingout.lightning");
			case "explosion", "explosion.player" -> PingOutLang.raw("damage.pingout.explosion");
			case "freeze" -> PingOutLang.raw("damage.pingout.freeze");
			default -> "";
		};
	}

	private static boolean isSelfProfile(Minecraft mc, GameProfile profile, UUID fallbackUuid) {
		UUID localUuid = mc.getUser() != null ? mc.getUser().getProfileId() : null;
		UUID playerUuid = mc.player != null ? mc.player.getUUID() : null;
		UUID pId = PingOutPlatform.profileId(profile);
		UUID senderUuid = pId != null ? pId : fallbackUuid;
		if (senderUuid != null && (senderUuid.equals(localUuid) || senderUuid.equals(playerUuid))) {
			return true;
		}
		String pName = PingOutPlatform.profileName(profile);
		return !pName.isEmpty() && PingOutMatcher.isSelfName(pName, localPlayerName(mc));
	}

	static String localPlayerName(Minecraft mc) {
		if (mc.player != null) {
			String pName = PingOutPlatform.profileName(mc.player.getGameProfile());
			if (!pName.isEmpty()) {
				return pName;
			}
		}
		if (mc.getUser() != null && mc.getUser().getName() != null) {
			return mc.getUser().getName();
		}
		return "";
	}

	private static String localPlayerNameOrDefault(Minecraft mc) {
		String name = localPlayerName(mc);
		return name.isEmpty() ? "Steve" : name;
	}

	private static String extractBody(Component component) {
		return component == null ? "" : PingOutMatcher.cleanText(component.getString());
	}

	private static String componentOrString(Object arg) {
		if (arg instanceof Component comp) {
			return extractBody(comp);
		}
		return arg == null ? "" : PingOutMatcher.cleanText(arg.toString());
	}

	private static String fmt(float hearts) {
		if (Math.abs(hearts - Math.round(hearts)) < 0.05F) {
			return String.format(Locale.ROOT, "%d", Math.round(hearts));
		}
		return String.format(Locale.ROOT, "%.1f", hearts);
	}
}
