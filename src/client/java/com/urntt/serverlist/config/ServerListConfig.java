package com.urntt.serverlist.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.urntt.serverlist.ServerListClient;
import com.urntt.serverlist.compat.OneConfigBridge;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The mod's own settings and the configuration mode, persisted as JSON. Every change is written to disk immediately.
 *
 * <p>Each on/off setting switches one feature that changes vanilla behavior. All of them are enabled by default,
 * except automatic reconnecting.
 */
public final class ServerListConfig implements ServerListSettings {
	private static final Logger LOGGER = LoggerFactory.getLogger(ServerListClient.MOD_ID);
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	/** The mode until the player picks another; it falls back to custom while OneConfig is not installed. */
	public static final ConfigMode DEFAULT_MODE = ConfigMode.ONECONFIG;

	private final Path path;
	private final Settings settings;

	private ServerListConfig(final Path path, final Settings settings) {
		this.path = path;
		this.settings = settings;
	}

	/**
	 * Returns the location of the config file in the Fabric config directory.
	 */
	public static Path defaultPath() {
		return FabricLoader.getInstance().getConfigDir().resolve(ServerListClient.MOD_ID + ".json");
	}

	/**
	 * Loads the configuration from {@code path}. A missing file is created with the defaults. An unreadable
	 * file falls back to the defaults and is left untouched until the next change is saved.
	 */
	public static ServerListConfig load(final Path path) {
		if (Files.notExists(path)) {
			ServerListConfig config = new ServerListConfig(path, new Settings());
			config.save();
			return config;
		}

		try {
			Settings settings = GSON.fromJson(Files.readString(path), Settings.class);
			return new ServerListConfig(path, settings != null ? settings.normalized() : new Settings());
		} catch (IOException | JsonParseException e) {
			LOGGER.warn("Failed to read config file {}, using defaults", path, e);
			return new ServerListConfig(path, new Settings());
		}
	}

	/**
	 * The mode stored in the file. It is OneConfig until the player picks another mode, and may name OneConfig even
	 * while OneConfig is not installed.
	 */
	public ConfigMode storedMode() {
		return this.settings.mode;
	}

	/**
	 * The mode that applies: OneConfig mode falls back to the custom settings while OneConfig is not available, so by
	 * default OneConfig applies when it is installed and the custom settings apply otherwise.
	 */
	public ConfigMode effectiveMode() {
		ConfigMode mode = this.settings.mode;
		return mode == ConfigMode.ONECONFIG && !OneConfigBridge.isAvailable() ? ConfigMode.CUSTOM : mode;
	}

	/** The settings that apply in the {@linkplain #effectiveMode() effective mode}. */
	public ServerListSettings effective() {
		return switch (this.effectiveMode()) {
			case DISABLED -> SettingValues.DISABLED;
			case CUSTOM -> this;
			case ONECONFIG -> OneConfigBridge.settings().orElse(this);
		};
	}

	public void setMode(final ConfigMode mode) {
		this.settings.mode = mode;
		this.save();
	}

	/** The custom settings never turn the whole mod off; {@link ConfigMode#DISABLED} does. */
	@Override
	public boolean enabled() {
		return SettingValues.DEFAULTS.enabled();
	}

	@Override
	public boolean dragToReorder() {
		return this.settings.dragToReorder;
	}

	public void setDragToReorder(final boolean value) {
		this.settings.dragToReorder = value;
		this.save();
	}

	@Override
	public boolean pauseMenuButton() {
		return this.settings.pauseMenuButton;
	}

	public void setPauseMenuButton(final boolean value) {
		this.settings.pauseMenuButton = value;
		this.save();
	}

	@Override
	public boolean searchBox() {
		return this.settings.searchBox;
	}

	public void setSearchBox(final boolean value) {
		this.settings.searchBox = value;
		this.save();
	}

	@Override
	public boolean showPingMs() {
		return this.settings.showPingMs;
	}

	public void setShowPingMs(final boolean value) {
		this.settings.showPingMs = value;
		this.save();
	}

	@Override
	public boolean fasterServerPings() {
		return this.settings.fasterServerPings;
	}

	public void setFasterServerPings(final boolean value) {
		this.settings.fasterServerPings = value;
		this.save();
	}

	@Override
	public boolean skipReverseDnsForIpAddresses() {
		return this.settings.skipReverseDnsForIpAddresses;
	}

	public void setSkipReverseDnsForIpAddresses(final boolean value) {
		this.settings.skipReverseDnsForIpAddresses = value;
		this.save();
	}

	@Override
	public boolean reconnectButton() {
		return this.settings.reconnectButton;
	}

	public void setReconnectButton(final boolean value) {
		this.settings.reconnectButton = value;
		this.save();
	}

	@Override
	public boolean autoReconnect() {
		return this.settings.autoReconnect;
	}

	public void setAutoReconnect(final boolean value) {
		this.settings.autoReconnect = value;
		this.save();
	}

	@Override
	public int reconnectDelaySeconds() {
		return this.settings.reconnectDelaySeconds;
	}

	public void setReconnectDelaySeconds(final int value) {
		this.settings.reconnectDelaySeconds = ReconnectRules.clampDelaySeconds(value);
		this.save();
	}

	@Override
	public int reconnectMaxAttempts() {
		return this.settings.reconnectMaxAttempts;
	}

	public void setReconnectMaxAttempts(final int value) {
		this.settings.reconnectMaxAttempts = ReconnectRules.clampMaxAttempts(value);
		this.save();
	}

	@Override
	public List<String> reconnectKeywords() {
		return this.settings.reconnectKeywords;
	}

	public void setReconnectKeywords(final List<String> value) {
		this.settings.reconnectKeywords = ReconnectRules.normalizeKeywords(value);
		this.save();
	}

	@Override
	public boolean joinActions() {
		return this.settings.joinActions;
	}

	public void setJoinActions(final boolean value) {
		this.settings.joinActions = value;
		this.save();
	}

	private void save() {
		try {
			Files.createDirectories(this.path.getParent());
			Files.writeString(this.path, GSON.toJson(this.settings));
		} catch (IOException e) {
			LOGGER.error("Failed to write config file {}", this.path, e);
		}
	}

	/**
	 * The serialized form. Field initializers are the defaults, which also apply to keys missing from the file.
	 */
	private static final class Settings {
		private ConfigMode mode = DEFAULT_MODE;
		private boolean dragToReorder = SettingValues.DEFAULTS.dragToReorder();
		private boolean pauseMenuButton = SettingValues.DEFAULTS.pauseMenuButton();
		private boolean searchBox = SettingValues.DEFAULTS.searchBox();
		private boolean showPingMs = SettingValues.DEFAULTS.showPingMs();
		private boolean fasterServerPings = SettingValues.DEFAULTS.fasterServerPings();
		private boolean skipReverseDnsForIpAddresses = SettingValues.DEFAULTS.skipReverseDnsForIpAddresses();
		private boolean reconnectButton = SettingValues.DEFAULTS.reconnectButton();
		private boolean autoReconnect = SettingValues.DEFAULTS.autoReconnect();
		private int reconnectDelaySeconds = SettingValues.DEFAULTS.reconnectDelaySeconds();
		private int reconnectMaxAttempts = SettingValues.DEFAULTS.reconnectMaxAttempts();
		private List<String> reconnectKeywords = SettingValues.DEFAULTS.reconnectKeywords();
		private boolean joinActions = SettingValues.DEFAULTS.joinActions();

		/** Repairs values that a hand-edited file left empty, misspelled or out of range. */
		private Settings normalized() {
			if (this.mode == null) {
				this.mode = DEFAULT_MODE;
			}
			this.reconnectDelaySeconds = ReconnectRules.clampDelaySeconds(this.reconnectDelaySeconds);
			this.reconnectMaxAttempts = ReconnectRules.clampMaxAttempts(this.reconnectMaxAttempts);
			this.reconnectKeywords = this.reconnectKeywords == null
					? SettingValues.DEFAULTS.reconnectKeywords()
					: ReconnectRules.normalizeKeywords(this.reconnectKeywords);
			return this;
		}
	}
}
