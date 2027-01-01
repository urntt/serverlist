package com.urntt.serverlist.compat.oneconfig;

import com.urntt.serverlist.ServerListClient;
import com.urntt.serverlist.config.ReconnectRules;
import com.urntt.serverlist.config.ServerListSettings;
import com.urntt.serverlist.config.SettingKeys;
import com.urntt.serverlist.config.SettingValues;
import java.util.Arrays;
import java.util.List;
import org.polyfrost.oneconfig.api.config.v1.Config;
import org.polyfrost.oneconfig.api.config.v1.annotations.MasterToggle;
import org.polyfrost.oneconfig.api.config.v1.annotations.Number;
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch;
import org.polyfrost.oneconfig.api.config.v1.annotations.TextList;

/**
 * The settings OneConfig manages in OneConfig mode, with the same defaults as the mod's own settings. Titles,
 * descriptions and subcategories are the mod's translation keys, which OneConfig translates.
 */
public final class ServerListOneConfig extends Config implements ServerListSettings {
	/**
	 * OneConfig keeps its files in the same config directory as the mod's own {@code serverlist.json} and watches them
	 * for changes, so its file needs a name of its own.
	 */
	private static final String FILE_NAME = ServerListClient.MOD_ID + "-oneconfig.json";

	/** The mod icon, as named in {@code fabric.mod.json}, as a resource path for OneConfig's mod card. */
	private static final String ICON_PATH = "/assets/" + ServerListClient.MOD_ID + "/icon.png";

	/** The toggle on the mod's OneConfig card. While it is off, every feature is off. */
	@MasterToggle
	public boolean enabled = true;

	@Switch(
			title = SettingKeys.DRAG_TO_REORDER,
			description = SettingKeys.DRAG_TO_REORDER + SettingKeys.TOOLTIP,
			subcategory = SettingKeys.SECTION_SERVER_LIST)
	public boolean dragToReorder = SettingValues.DEFAULTS.dragToReorder();

	@Switch(
			title = SettingKeys.SEARCH_BOX,
			description = SettingKeys.SEARCH_BOX + SettingKeys.TOOLTIP,
			subcategory = SettingKeys.SECTION_SERVER_LIST)
	public boolean searchBox = SettingValues.DEFAULTS.searchBox();

	@Switch(
			title = SettingKeys.SHOW_PING_MS,
			description = SettingKeys.SHOW_PING_MS + SettingKeys.TOOLTIP,
			subcategory = SettingKeys.SECTION_SERVER_LIST)
	public boolean showPingMs = SettingValues.DEFAULTS.showPingMs();

	@Switch(
			title = SettingKeys.PAUSE_MENU_BUTTON,
			description = SettingKeys.PAUSE_MENU_BUTTON + SettingKeys.TOOLTIP,
			subcategory = SettingKeys.SECTION_SERVER_LIST)
	public boolean pauseMenuButton = SettingValues.DEFAULTS.pauseMenuButton();

	@Switch(
			title = SettingKeys.FASTER_SERVER_PINGS,
			description = SettingKeys.FASTER_SERVER_PINGS + SettingKeys.TOOLTIP,
			subcategory = SettingKeys.SECTION_PINGS)
	public boolean fasterServerPings = SettingValues.DEFAULTS.fasterServerPings();

	@Switch(
			title = SettingKeys.SKIP_REVERSE_DNS,
			description = SettingKeys.SKIP_REVERSE_DNS + SettingKeys.TOOLTIP,
			subcategory = SettingKeys.SECTION_PINGS)
	public boolean skipReverseDnsForIpAddresses = SettingValues.DEFAULTS.skipReverseDnsForIpAddresses();

	@Switch(
			title = SettingKeys.RECONNECT_BUTTON,
			description = SettingKeys.RECONNECT_BUTTON + SettingKeys.TOOLTIP,
			subcategory = SettingKeys.SECTION_RECONNECT)
	public boolean reconnectButton = SettingValues.DEFAULTS.reconnectButton();

	@Switch(
			title = SettingKeys.AUTO_RECONNECT,
			description = SettingKeys.AUTO_RECONNECT + SettingKeys.TOOLTIP,
			subcategory = SettingKeys.SECTION_RECONNECT)
	public boolean autoReconnect = SettingValues.DEFAULTS.autoReconnect();

	// Numbers instead of sliders, because OneConfig limits the text box next to a slider to the slider's range.
	@Number(
			title = SettingKeys.RECONNECT_DELAY,
			description = SettingKeys.RECONNECT_DELAY + SettingKeys.TOOLTIP,
			subcategory = SettingKeys.SECTION_RECONNECT,
			min = 0.0F,
			max = Float.MAX_VALUE)
	public float reconnectDelaySeconds = (float) SettingValues.DEFAULTS.reconnectDelaySeconds();

	/** A whole number, but a {@code float} like in earlier versions, so that saved values are kept. */
	@Number(
			title = SettingKeys.RECONNECT_MAX_ATTEMPTS,
			description = SettingKeys.RECONNECT_MAX_ATTEMPTS + SettingKeys.TOOLTIP,
			subcategory = SettingKeys.SECTION_RECONNECT,
			min = -1.0F,
			max = Integer.MAX_VALUE)
	public float reconnectMaxAttempts = SettingValues.DEFAULTS.reconnectMaxAttempts();

	@TextList(
			title = SettingKeys.RECONNECT_KEYWORDS,
			description = SettingKeys.RECONNECT_KEYWORDS + SettingKeys.TOOLTIP,
			subcategory = SettingKeys.SECTION_RECONNECT)
	public String[] reconnectKeywords = SettingValues.DEFAULTS.reconnectKeywords().toArray(String[]::new);

	@Switch(
			title = SettingKeys.JOIN_ACTIONS,
			description = SettingKeys.JOIN_ACTIONS + SettingKeys.TOOLTIP,
			subcategory = SettingKeys.SECTION_JOIN_ACTIONS)
	public boolean joinActions = SettingValues.DEFAULTS.joinActions();

	public ServerListOneConfig() {
		super(FILE_NAME, ICON_PATH, ServerListClient.MOD_ID, Category.QOL);
	}

	/** The settings that apply in OneConfig mode, which are all off while the card's toggle is off. */
	ServerListSettings applied() {
		return this.enabled ? this : SettingValues.DISABLED;
	}

	@Override
	public boolean enabled() {
		return this.enabled;
	}

	@Override
	public boolean dragToReorder() {
		return this.dragToReorder;
	}

	@Override
	public boolean pauseMenuButton() {
		return this.pauseMenuButton;
	}

	@Override
	public boolean searchBox() {
		return this.searchBox;
	}

	@Override
	public boolean showPingMs() {
		return this.showPingMs;
	}

	@Override
	public boolean fasterServerPings() {
		return this.fasterServerPings;
	}

	@Override
	public boolean skipReverseDnsForIpAddresses() {
		return this.skipReverseDnsForIpAddresses;
	}

	@Override
	public boolean reconnectButton() {
		return this.reconnectButton;
	}

	@Override
	public boolean autoReconnect() {
		return this.autoReconnect;
	}

	@Override
	public double reconnectDelaySeconds() {
		// Through the text, because a direct conversion would show 0.1 as 0.10000000149011612.
		return ReconnectRules.validDelaySeconds(Double.parseDouble(Float.toString(this.reconnectDelaySeconds)));
	}

	@Override
	public int reconnectMaxAttempts() {
		return Math.round(this.reconnectMaxAttempts);
	}

	@Override
	public List<String> reconnectKeywords() {
		return ReconnectRules.normalizeKeywords(Arrays.asList(this.reconnectKeywords));
	}

	@Override
	public boolean joinActions() {
		return this.joinActions;
	}
}
