package com.urntt.serverlist.config;

import java.util.List;

/**
 * An immutable set of settings.
 */
public record SettingValues(
		boolean enabled,
		boolean dragToReorder,
		boolean pauseMenuButton,
		boolean searchBox,
		boolean showPingMs,
		boolean fasterServerPings,
		boolean skipReverseDnsForIpAddresses,
		boolean reconnectButton,
		boolean autoReconnect,
		double reconnectDelaySeconds,
		int reconnectMaxAttempts,
		List<String> reconnectKeywords,
		boolean joinActions) implements ServerListSettings {
	/**
	 * The defaults of the mod's own settings and of its OneConfig settings: every feature is on, except automatic
	 * reconnecting, which acts without the player and is therefore opt-in.
	 */
	public static final SettingValues DEFAULTS = new SettingValues(
			true, true, true, true, true, true, true, true, false,
			ReconnectRules.DEFAULT_DELAY_SECONDS, ReconnectRules.DEFAULT_MAX_ATTEMPTS, ReconnectRules.DEFAULT_KEYWORDS, true);

	/** Vanilla behavior, applied while the mod is disabled. */
	public static final SettingValues DISABLED = new SettingValues(
			false, false, false, false, false, false, false, false, false,
			ReconnectRules.DEFAULT_DELAY_SECONDS, ReconnectRules.DEFAULT_MAX_ATTEMPTS, ReconnectRules.DEFAULT_KEYWORDS, false);

	/** Copies the current values of {@code settings}. */
	public static SettingValues copyOf(final ServerListSettings settings) {
		return new SettingValues(
				settings.enabled(),
				settings.dragToReorder(),
				settings.pauseMenuButton(),
				settings.searchBox(),
				settings.showPingMs(),
				settings.fasterServerPings(),
				settings.skipReverseDnsForIpAddresses(),
				settings.reconnectButton(),
				settings.autoReconnect(),
				settings.reconnectDelaySeconds(),
				settings.reconnectMaxAttempts(),
				settings.reconnectKeywords(),
				settings.joinActions());
	}
}
