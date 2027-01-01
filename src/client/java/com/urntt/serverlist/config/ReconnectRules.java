package com.urntt.serverlist.config;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * Defaults and limits of the automatic reconnecting settings, shared by the mod's own configuration and the
 * OneConfig integration.
 */
public final class ReconnectRules {
	public static final double DEFAULT_DELAY_SECONDS = 10;
	/** Zero reconnects at once. There is no upper limit. */
	public static final NumberRules DELAY_SECONDS = new NumberRules(5, 300, false, false);

	public static final int DEFAULT_MAX_ATTEMPTS = 20;
	/** Zero never reconnects automatically, and a negative number never gives up. */
	public static final NumberRules MAX_ATTEMPTS = new NumberRules(1, 100, true, true);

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

	/** Returns {@code seconds}, or the default if a file edited by hand holds a delay that is not possible. */
	public static double validDelaySeconds(final double seconds) {
		return DELAY_SECONDS.accepts(seconds) ? seconds : DEFAULT_DELAY_SECONDS;
	}

	/** Whether a limit of {@code maxAttempts} allows an attempt with this number, counted from 1. */
	public static boolean allowsAttempt(final int maxAttempts, final int attempt) {
		return maxAttempts < 0 || attempt <= maxAttempts;
	}

	/** A limit of attempts, as shown to the player. */
	public static Component maxAttemptsLabel(final int maxAttempts) {
		return maxAttempts < 0 ? Component.translatable(SettingKeys.UNLIMITED) : Component.literal(Integer.toString(maxAttempts));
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
