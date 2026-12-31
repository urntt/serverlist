package com.urntt.serverlist.config;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * Defaults and limits of the automatic reconnecting settings, shared by the mod's own configuration and the
 * OneConfig integration. The numbers are compile-time constants so that OneConfig's option annotations can use them.
 */
public final class ReconnectRules {
	public static final int DEFAULT_DELAY_SECONDS = 10;
	public static final int MIN_DELAY_SECONDS = 5;
	public static final int MAX_DELAY_SECONDS = 300;

	public static final int DEFAULT_MAX_ATTEMPTS = 20;
	public static final int MIN_MAX_ATTEMPTS = 1;
	public static final int MAX_MAX_ATTEMPTS = 100;

	/**
	 * Disconnect reasons that a reconnect can fix: timeouts, broken connections and server restarts. The English
	 * keywords also match vanilla's own messages in every other game language (see {@code ReconnectKeywords}); the
	 * Chinese ones are for messages that servers and operating systems send in Chinese.
	 */
	public static final List<String> DEFAULT_KEYWORDS = List.of(
			"timed out",
			"end of stream",
			"connection reset",
			"connection refused",
			"forcibly closed",
			"lost connection",
			"server closed",
			"restart",
			"reboot",
			"超时",
			"数据流终止",
			"远程主机强迫关闭",
			"服务器已关闭",
			"重启");

	private ReconnectRules() {
	}

	static int clampDelaySeconds(final int seconds) {
		return Math.clamp(seconds, MIN_DELAY_SECONDS, MAX_DELAY_SECONDS);
	}

	static int clampMaxAttempts(final int attempts) {
		return Math.clamp(attempts, MIN_MAX_ATTEMPTS, MAX_MAX_ATTEMPTS);
	}

	/** Trims the keywords and drops blank ones, which would match every reason, and duplicates. */
	public static List<String> normalizeKeywords(final Iterable<@Nullable String> keywords) {
		Set<String> normalized = new LinkedHashSet<>();
		for (String keyword : keywords) {
			if (keyword != null && !keyword.isBlank()) {
				normalized.add(keyword.strip());
			}
		}
		return List.copyOf(normalized);
	}
}
