package com.lyphodium.pingout;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Optimized, allocation-light text parsing and span matching for chat mentions and direct messages.
 * All player-specific and custom-keyword regexes are compiled once and cached.
 */
public final class PingOutMatcher {
	private static final int MAX_PREVIEW_LEN = 220;
	private static final Pattern FORMATTING_CODES = Pattern.compile("\u00a7[0-9a-fk-orxA-FK-ORX]");
	private static final Pattern WHITESPACE = Pattern.compile("\\s+");
	private static final Pattern LEADING_TAGS = Pattern.compile("^(?:\\[[^\\]]*\\]\\s*)+");
	private static final Pattern KEYWORD_SPLIT = Pattern.compile("[,;\\r\\n]+");

	private static final Pattern[] OUTGOING_DM_PATTERNS = {
			Pattern.compile("^(?:you\\s+whisper\\s+to\\s+|вы\\s+шепчете\\s+)", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE),
			Pattern.compile("^\\[?(?:me|you|я|вы)\\s*(?:->|»|>)\\s*.+\\]?\\s*[:»>\\-]?", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE),
			Pattern.compile("^(?:to|кому)\\s+\\S+\\s*:", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE),
			Pattern.compile("^\\[?(?:pm|dm|msg|лс)\\]?\\s*(?:to|для|->)\\s+", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE),
	};

	private static final Pattern DM_ARROW_TO_ME = Pattern.compile(
			"^(?:\\[\\s*([^\\]\\[()>\\-]+?)\\s*(?:->|»|>)\\s*(?:me|you|мне|я|вам)\\s*\\]|\\(\\s*([^\\]\\[()>\\-]+?)\\s*(?:->|»|>)\\s*(?:me|you|мне|я|вам)\\s*\\)|([^\\]\\[()>:\\s\\-]+)\\s*(?:->|»|>)\\s*(?:me|you|мне|я|вам))\\s*[:»>\\-]?\\s*(.+)$",
			Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
	);
	private static final Pattern DM_ARROW_FROM = Pattern.compile(
			"^(?:\\[\\s*(?:me|you|мне|я|вам)\\s*(?:<-|«|<)\\s*([^\\]\\[()<\\-]+?)\\s*\\]|\\(\\s*(?:me|you|мне|я|вам)\\s*(?:<-|«|<)\\s*([^\\]\\[()<\\-]+?)\\s*\\)|(?:me|you|мне|я|вам)\\s*(?:<-|«|<)\\s*([^\\]\\[()<:\\s\\-]+))\\s*[:»>\\-]?\\s*(.+)$",
			Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
	);
	private static final Pattern DM_WHISPER = Pattern.compile(
			"^(.+?)\\s+(?:whispers(?:\\s+to\\s+you)?|шепчет(?:\\s+вам)?):\\s*(.+)$",
			Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
	);
	private static final Pattern DM_FROM_PREFIX = Pattern.compile(
			"^(?:from|от)\\s+([\\p{L}\\p{N}_]{2,24}):\\s*(.+)$",
			Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
	);
	private static final Pattern DM_TAG_PREFIX = Pattern.compile(
			"^(?:\\[(?:pm|dm|msg|whisper|лс|шёпот|шепот)\\]|\\((?:pm|dm|msg|whisper|лс)\\)|(?:pm|dm|msg|лс)\\s*[|»])\\s*(.+)$",
			Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
	);
	private static final Pattern DM_TAG_SENDER = Pattern.compile("^([^:»>\\-]{1,32})\\s*[:»>]\\s*(.+)$");
	private static final Pattern SIMPLE_BRACKET_SENDER = Pattern.compile("^<([A-Za-z0-9_]{1,24})>\\s*(.*)$");
	private static final Pattern COLON_SENDER = Pattern.compile("^(?:\\[[^\\]]{1,24}\\]\\s*)*([A-Za-z0-9_]{1,24})\\s*[:»>]\\s*(.*)$");

	// Cached compiled state (rebuilt only when nick or customKeywords changes)
	private static volatile CompiledTriggers cachedTriggers;
	private static volatile String cachedNickKey = "";
	private static volatile Pattern cachedSelfArrow;
	private static volatile Pattern cachedArrowToNick;

	public record DirectMessage(String sender, String body) {
	}

	public record Span(int start, int end) {
	}

	private record KeywordEntry(String text, boolean wordBoundary, Pattern pattern) {
	}

	private record CompiledTriggers(String nick, String keywords, List<KeywordEntry> entries) {
	}

	private PingOutMatcher() {
	}

	public static String cleanText(String input) {
		if (input == null || input.isEmpty()) {
			return "";
		}
		String s = input.indexOf('\u00a7') >= 0 ? FORMATTING_CODES.matcher(input).replaceAll("") : input;
		if (needsWhitespaceCollapse(s)) {
			s = WHITESPACE.matcher(s).replaceAll(" ").trim();
		} else {
			s = s.trim();
		}
		return truncate(s, MAX_PREVIEW_LEN);
	}

	private static boolean needsWhitespaceCollapse(String s) {
		boolean prevSpace = false;
		for (int i = 0; i < s.length(); i++) {
			char c = s.charAt(i);
			if (c == '\n' || c == '\r' || c == '\t') {
				return true;
			}
			if (c == ' ') {
				if (prevSpace) {
					return true;
				}
				prevSpace = true;
			} else {
				prevSpace = false;
			}
		}
		return false;
	}

	public static String truncate(String text, int maxLen) {
		if (text == null) {
			return "";
		}
		if (text.length() <= maxLen) {
			return text;
		}
		if (maxLen <= 3) {
			return text.substring(0, maxLen);
		}
		return text.substring(0, maxLen - 3).trim() + "...";
	}

	public static boolean isOutgoingDirectMessage(String rawText, String localPlayerName) {
		String text = cleanText(rawText);
		if (text.isEmpty()) {
			return false;
		}
		for (Pattern p : OUTGOING_DM_PATTERNS) {
			if (p.matcher(text).find()) {
				return true;
			}
		}
		if (localPlayerName != null && !localPlayerName.isBlank()) {
			ensureNickPatterns(localPlayerName.trim());
			Pattern selfArrow = cachedSelfArrow;
			if (selfArrow != null && selfArrow.matcher(text).find()) {
				return true;
			}
		}
		return false;
	}

	public static Optional<DirectMessage> matchDirectMessage(String rawText, String localPlayerName) {
		String text = cleanText(rawText);
		if (text.isEmpty() || isOutgoingDirectMessage(text, localPlayerName)) {
			return Optional.empty();
		}

		Matcher m = DM_WHISPER.matcher(text);
		if (m.matches()) {
			return Optional.of(new DirectMessage(trimSender(m.group(1)), m.group(2).trim()));
		}

		m = DM_ARROW_TO_ME.matcher(text);
		if (m.matches()) {
			String sender = trimSender(firstNonNull(m.group(1), m.group(2), m.group(3)));
			if (!isSelfName(sender, localPlayerName) && !sender.isEmpty()) {
				return Optional.of(new DirectMessage(sender, m.group(4).trim()));
			}
		}

		m = DM_ARROW_FROM.matcher(text);
		if (m.matches()) {
			String sender = trimSender(firstNonNull(m.group(1), m.group(2), m.group(3)));
			if (!isSelfName(sender, localPlayerName) && !sender.isEmpty()) {
				return Optional.of(new DirectMessage(sender, m.group(4).trim()));
			}
		}

		if (localPlayerName != null && !localPlayerName.isBlank()) {
			ensureNickPatterns(localPlayerName.trim());
			Pattern arrowToNick = cachedArrowToNick;
			if (arrowToNick != null) {
				m = arrowToNick.matcher(text);
				if (m.matches()) {
					String sender = trimSender(firstNonNull(m.group(1), m.group(2), m.group(3)));
					if (!isSelfName(sender, localPlayerName) && !sender.isEmpty()) {
						return Optional.of(new DirectMessage(sender, m.group(4).trim()));
					}
				}
			}
		}

		m = DM_FROM_PREFIX.matcher(text);
		if (m.matches()) {
			String sender = trimSender(m.group(1));
			if (!isSelfName(sender, localPlayerName)) {
				return Optional.of(new DirectMessage(sender, m.group(2).trim()));
			}
		}

		m = DM_TAG_PREFIX.matcher(text);
		if (m.matches()) {
			String rest = m.group(1).trim();
			if (isOutgoingDirectMessage(rest, localPlayerName)) {
				return Optional.empty();
			}
			Matcher sm = DM_TAG_SENDER.matcher(rest);
			if (sm.matches()) {
				String sender = trimSender(sm.group(1));
				if (!isSelfName(sender, localPlayerName)) {
					return Optional.of(new DirectMessage(sender, sm.group(2).trim()));
				}
			}
			return Optional.of(new DirectMessage("", rest));
		}

		return Optional.empty();
	}

	/**
	 * Strips a leading chat sender prefix when the local player sent the message themselves.
	 * Returns null when the message was authored by the local player.
	 */
	public static String stripSenderIfSelf(String rawText, String localPlayerName) {
		String text = cleanText(rawText);
		if (text.isEmpty() || localPlayerName == null || localPlayerName.isBlank()) {
			return text;
		}
		Matcher m = SIMPLE_BRACKET_SENDER.matcher(text);
		if (m.matches() && isSelfName(m.group(1), localPlayerName)) {
			return null;
		}
		m = COLON_SENDER.matcher(text);
		if (m.matches() && isSelfName(m.group(1), localPlayerName)) {
			return null;
		}
		return text;
	}

	/**
	 * Returns the matching nickname/keyword trigger in messageBody, or null if none matched.
	 * Uses a zero-allocation case-insensitive substring pre-check before touching regexes.
	 */
	public static String findMentionTrigger(String messageBody, String localPlayerName, String customKeywords) {
		if (messageBody == null || messageBody.isEmpty()) {
			return null;
		}
		List<KeywordEntry> entries = getTriggers(localPlayerName, customKeywords);
		if (entries.isEmpty()) {
			return null;
		}
		String body = messageBody.indexOf('\u00a7') >= 0 ? FORMATTING_CODES.matcher(messageBody).replaceAll("") : messageBody;
		for (KeywordEntry entry : entries) {
			if (indexOfIgnoreCase(body, entry.text(), 0) < 0) {
				continue;
			}
			if (!entry.wordBoundary() || entry.pattern().matcher(body).find()) {
				return entry.text();
			}
		}
		return null;
	}

	/**
	 * Finds all non-overlapping highlight spans inside rawText (without stripping formatting).
	 * Returns an empty list with minimal overhead when nothing matches.
	 */
	public static List<Span> findMentionSpans(String rawText, String localPlayerName, String customKeywords) {
		if (rawText == null || rawText.isEmpty()) {
			return Collections.emptyList();
		}
		List<KeywordEntry> entries = getTriggers(localPlayerName, customKeywords);
		if (entries.isEmpty()) {
			return Collections.emptyList();
		}

		List<Span> found = null;
		for (KeywordEntry entry : entries) {
			if (indexOfIgnoreCase(rawText, entry.text(), 0) < 0) {
				continue;
			}
			if (entry.wordBoundary()) {
				Matcher m = entry.pattern().matcher(rawText);
				while (m.find()) {
					if (found == null) {
						found = new ArrayList<>(4);
					}
					found.add(new Span(m.start(), m.end()));
				}
			} else {
				int idx = 0;
				int step = entry.text().length();
				while ((idx = indexOfIgnoreCase(rawText, entry.text(), idx)) >= 0) {
					if (found == null) {
						found = new ArrayList<>(4);
					}
					found.add(new Span(idx, idx + step));
					idx += step;
				}
			}
		}
		if (found == null) {
			return Collections.emptyList();
		}
		if (found.size() <= 1) {
			return found;
		}
		found.sort(Comparator.comparingInt(Span::start).thenComparingInt(s -> -(s.end() - s.start())));
		List<Span> merged = new ArrayList<>(found.size());
		Span cur = found.get(0);
		for (int i = 1; i < found.size(); i++) {
			Span next = found.get(i);
			if (next.start() <= cur.end()) {
				if (next.end() > cur.end()) {
					cur = new Span(cur.start(), next.end());
				}
			} else {
				merged.add(cur);
				cur = next;
			}
		}
		merged.add(cur);
		return merged;
	}

	public static boolean isSelfName(String candidate, String localPlayerName) {
		if (candidate == null || localPlayerName == null) {
			return false;
		}
		return candidate.trim().equalsIgnoreCase(localPlayerName.trim());
	}

	private static void ensureNickPatterns(String nick) {
		if (nick.equals(cachedNickKey)) {
			return;
		}
		String escaped = Pattern.quote(nick);
		cachedSelfArrow = Pattern.compile(
				"^(?:\\[|\\()?\\s*" + escaped + "\\s*(?:->|»|>)\\s*[^\\]\\[()>\\-]+",
				Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
		);
		cachedArrowToNick = Pattern.compile(
				"^(?:\\[\\s*([^\\]\\[()>\\-]+?)\\s*(?:->|»|>)\\s*" + escaped + "\\s*\\]|\\(\\s*([^\\]\\[()>\\-]+?)\\s*(?:->|»|>)\\s*" + escaped + "\\s*\\)|([^\\]\\[()>:\\s\\-]+)\\s*(?:->|»|>)\\s*" + escaped + ")\\s*[:»>\\-]?\\s*(.+)$",
				Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
		);
		cachedNickKey = nick;
	}

	private static List<KeywordEntry> getTriggers(String localPlayerName, String customKeywords) {
		String nick = localPlayerName == null ? "" : localPlayerName.trim();
		String kw = customKeywords == null ? "" : customKeywords;
		CompiledTriggers cur = cachedTriggers;
		if (cur != null && cur.nick().equals(nick) && cur.keywords().equals(kw)) {
			return cur.entries();
		}
		List<KeywordEntry> entries = new ArrayList<>();
		if (nick.length() >= 2) {
			entries.add(compileEntry(nick));
		}
		if (!kw.isBlank()) {
			String[] parts = KEYWORD_SPLIT.split(kw);
			for (String raw : parts) {
				String trimmed = raw.trim();
				if (trimmed.length() < 2 || trimmed.equalsIgnoreCase(nick)) {
					continue;
				}
				entries.add(compileEntry(trimmed));
			}
		}
		cachedTriggers = new CompiledTriggers(nick, kw, entries);
		return entries;
	}

	private static KeywordEntry compileEntry(String token) {
		boolean word = isSimpleWord(token);
		Pattern pattern = word
				? Pattern.compile("(?<![\\p{L}\\p{N}_])" + Pattern.quote(token) + "(?![\\p{L}\\p{N}_])",
						Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE)
				: null;
		return new KeywordEntry(token, word, pattern);
	}

	private static int indexOfIgnoreCase(String haystack, String needle, int fromIndex) {
		int hLen = haystack.length();
		int nLen = needle.length();
		if (nLen == 0) {
			return fromIndex;
		}
		int max = hLen - nLen;
		char first = needle.charAt(0);
		for (int i = fromIndex; i <= max; i++) {
			if (!charsEqualIgnoreCase(haystack.charAt(i), first)) {
				continue;
			}
			boolean match = true;
			for (int j = 1; j < nLen; j++) {
				if (!charsEqualIgnoreCase(haystack.charAt(i + j), needle.charAt(j))) {
					match = false;
					break;
				}
			}
			if (match) {
				return i;
			}
		}
		return -1;
	}

	private static boolean charsEqualIgnoreCase(char a, char b) {
		if (a == b) {
			return true;
		}
		char la = Character.toLowerCase(a);
		char lb = Character.toLowerCase(b);
		return la == lb || Character.toUpperCase(la) == Character.toUpperCase(lb);
	}

	private static String firstNonNull(String a, String b, String c) {
		if (a != null) {
			return a;
		}
		return b != null ? b : (c != null ? c : "");
	}

	private static String trimSender(String raw) {
		if (raw == null || raw.isEmpty()) {
			return "";
		}
		String s = raw.trim();
		if (s.startsWith("[")) {
			s = LEADING_TAGS.matcher(s).replaceAll("").trim();
		}
		return truncate(s, 32);
	}

	private static boolean isSimpleWord(String value) {
		for (int i = 0; i < value.length(); i++) {
			char c = value.charAt(i);
			if (!Character.isLetterOrDigit(c) && c != '_') {
				return false;
			}
		}
		return true;
	}
}
