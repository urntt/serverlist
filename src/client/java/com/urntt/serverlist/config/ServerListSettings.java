package com.urntt.serverlist.config;

import java.util.List;

/**
 * The values every feature reads. Implemented by the mod's own configuration, by the OneConfig integration and by
 * the constant {@link SettingValues} sets.
 */
public interface ServerListSettings {
	/**
	 * Whether the mod is on at all. Features without a switch of their own follow it: the edit, delete and
	 * open-server-list key bindings, which unbinding turns off, and what players set per server.
	 */
	boolean enabled();

	/** Whether saved servers can be reordered by dragging them in the server list. */
	boolean dragToReorder();

	/** Whether the pause menu shows a button that opens the server list. */
	boolean pauseMenuButton();

	/** Whether the server list shows a search box above its buttons. */
	boolean searchBox();

	/** Whether each server entry shows its latency in milliseconds. */
	boolean showPingMs();

	/** Whether the server list pings more servers at once than vanilla does. */
	boolean fasterServerPings();

	/** Whether literal IP addresses skip the reverse DNS lookup when pinging or joining a server. */
	boolean skipReverseDnsForIpAddresses();

	/** Whether the screen shown after losing the connection to a server has a button that reconnects. */
	boolean reconnectButton();

	/** Whether servers without a setting of their own are reconnected to automatically. */
	boolean autoReconnect();

	/** How long to wait before each automatic attempt; 0 reconnects at once. */
	double reconnectDelaySeconds();

	/** How many automatic attempts in a row to make before giving up: 0 makes none, a negative number never gives up. */
	int reconnectMaxAttempts();

	/** Automatic reconnecting only happens when the disconnect reason contains one of these. */
	List<String> reconnectKeywords();

	/** Whether the actions set for a server run after joining it. */
	boolean joinActions();
}
