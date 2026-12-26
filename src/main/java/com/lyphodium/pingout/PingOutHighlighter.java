package com.lyphodium.pingout;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.TranslatableContents;

import java.util.List;

/**
 * Lossless Component highlighter that tints matched nickname and keyword spans while preserving
 * all click events, hover events, fonts, bold/italic styles, and sibling structure.
 * Performs zero allocations when a message has no mention matches.
 */
public final class PingOutHighlighter {
	private static final ThreadLocal<Boolean> SUPPRESSED = ThreadLocal.withInitial(() -> Boolean.FALSE);

	private PingOutHighlighter() {
	}

	public static void runSuppressed(Runnable action) {
		SUPPRESSED.set(Boolean.TRUE);
		try {
			action.run();
		} finally {
			SUPPRESSED.set(Boolean.FALSE);
		}
	}

	public static Component highlightIfNeeded(Component message) {
		if (message == null || Boolean.TRUE.equals(SUPPRESSED.get())) {
			return message;
		}
		PingOutConfig cfg = PingOut.config();
		if (!cfg.enabled || !cfg.highlightMentions) {
			return message;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc == null) {
			return message;
		}
		String localName = PingOutController.localPlayerName(mc);
		String keywords = cfg.customKeywords;
		if ((localName == null || localName.isBlank()) && (keywords == null || keywords.isBlank())) {
			return message;
		}

		// Fast path for standard vanilla player chat: only highlight the message body (arg 1),
		// never the sender header (arg 0), unless triggerOnSelf is turned on.
		if (message.getContents() instanceof TranslatableContents tr) {
			String key = tr.getKey();
			if ("chat.type.text".equals(key) || "chat.type.team.text".equals(key) || "chat.type.emote".equals(key)) {
				Object[] args = tr.getArgs();
				if (args.length >= 2 && args[1] instanceof Component bodyComp) {
					if (!cfg.triggerOnSelf && args[0] instanceof Component senderComp
							&& PingOutMatcher.isSelfName(senderComp.getString(), localName)) {
						return message;
					}
					String bodyText = bodyComp.getString();
					if (PingOutMatcher.findMentionTrigger(bodyText, localName, keywords) == null) {
						return message;
					}
					Object[] newArgs = args.clone();
					newArgs[1] = tintComponent(bodyComp, localName, keywords, cfg.highlightColor);
					MutableComponent rebuilt = Component.translatableWithFallback(key, tr.getFallback(), newArgs)
							.withStyle(message.getStyle());
					for (Component sibling : message.getSiblings()) {
						rebuilt.append(tintComponent(sibling, localName, keywords, cfg.highlightColor));
					}
					return rebuilt;
				}
			}
		}

		String full = message.getString();
		if (!cfg.triggerOnSelf && PingOutMatcher.stripSenderIfSelf(full, localName) == null) {
			return message;
		}
		if (PingOutMatcher.findMentionTrigger(full, localName, keywords) == null) {
			return message;
		}
		return tintComponent(message, localName, keywords, cfg.highlightColor);
	}

	private static Component tintComponent(Component original, String localName, String keywords, int rgb) {
		MutableComponent out = Component.empty().withStyle(original.getStyle());
		boolean[] changed = new boolean[1];

		PingOutPlatform.visitComponent(original, (style, text) -> {
			if (text.isEmpty()) {
				return;
			}
			List<PingOutMatcher.Span> spans = PingOutMatcher.findMentionSpans(text, localName, keywords);
			if (spans.isEmpty()) {
				out.append(Component.literal(text).withStyle(style));
				return;
			}
			changed[0] = true;
			Style highlightStyle = style.withColor(rgb);
			int cursor = 0;
			for (PingOutMatcher.Span span : spans) {
				if (span.start() > cursor) {
					out.append(Component.literal(text.substring(cursor, span.start())).withStyle(style));
				}
				out.append(Component.literal(text.substring(span.start(), span.end())).withStyle(highlightStyle));
				cursor = span.end();
			}
			if (cursor < text.length()) {
				out.append(Component.literal(text.substring(cursor)).withStyle(style));
			}
		});

		return changed[0] ? out : original;
	}
}
