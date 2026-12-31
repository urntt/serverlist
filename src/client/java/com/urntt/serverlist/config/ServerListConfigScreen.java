package com.urntt.serverlist.config;

import com.urntt.serverlist.ServerListClient;
import com.urntt.serverlist.compat.OneConfigBridge;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * The configuration screen, built from vanilla widgets. Opened from Mod Menu or with its key binding.
 *
 * <p>The mode button comes first. The settings below it can only be edited in custom mode; otherwise they are greyed
 * out and show the values that currently apply.
 */
public final class ServerListConfigScreen extends OptionsSubScreen {
	public static final Component TITLE = Component.translatable(SettingKeys.TITLE);

	private final ServerListConfig config = ServerListClient.config();

	public ServerListConfigScreen(final @Nullable Screen lastScreen) {
		super(lastScreen, Minecraft.getInstance().options, TITLE);
	}

	/** Shows the screen on top of whatever screen is open. */
	public static void open(final Minecraft minecraft) {
		minecraft.gui.setScreen(new ServerListConfigScreen(minecraft.gui.screen()));
	}

	@Override
	protected void addOptions() {
		ConfigMode mode = this.config.effectiveMode();
		boolean editable = mode == ConfigMode.CUSTOM;
		ServerListSettings shown = this.config.effective();

		this.list.addBig(this.createModeButton(mode));
		if (mode == ConfigMode.ONECONFIG) {
			this.list.addBig(Button.builder(Component.translatable(SettingKeys.OPEN_ONECONFIG), button -> OneConfigBridge.openOneConfig()).build());
		}

		this.list.addHeader(Component.translatable(SettingKeys.SECTION_SERVER_LIST));
		this.list.addBig(toggle(SettingKeys.DRAG_TO_REORDER, shown.dragToReorder(), editable, this.config::setDragToReorder));
		this.list.addBig(toggle(SettingKeys.SEARCH_BOX, shown.searchBox(), editable, this.config::setSearchBox));
		this.list.addBig(toggle(SettingKeys.SHOW_PING_MS, shown.showPingMs(), editable, this.config::setShowPingMs));
		this.list.addBig(toggle(SettingKeys.PAUSE_MENU_BUTTON, shown.pauseMenuButton(), editable, this.config::setPauseMenuButton));
		this.list.addBig(Button.builder(Component.translatable("controls.keybinds"),
				button -> this.minecraft.gui.setScreen(new KeyBindsScreen(this, this.options))).build());

		this.list.addHeader(Component.translatable(SettingKeys.SECTION_PINGS));
		this.list.addBig(toggle(SettingKeys.FASTER_SERVER_PINGS, shown.fasterServerPings(), editable, this.config::setFasterServerPings));
		this.list.addBig(toggle(SettingKeys.SKIP_REVERSE_DNS, shown.skipReverseDnsForIpAddresses(), editable, this.config::setSkipReverseDnsForIpAddresses));

		this.list.addHeader(Component.translatable(SettingKeys.SECTION_RECONNECT));
		this.list.addBig(toggle(SettingKeys.RECONNECT_BUTTON, shown.reconnectButton(), editable, this.config::setReconnectButton));
		this.list.addBig(toggle(SettingKeys.AUTO_RECONNECT, shown.autoReconnect(), editable, this.config::setAutoReconnect));
		this.list.addBig(this.slider(SettingKeys.RECONNECT_DELAY, ReconnectRules.MIN_DELAY_SECONDS, ReconnectRules.MAX_DELAY_SECONDS,
				seconds -> Component.translatable(SettingKeys.SECONDS, seconds), shown.reconnectDelaySeconds(), editable, this.config::setReconnectDelaySeconds));
		this.list.addBig(this.slider(SettingKeys.RECONNECT_MAX_ATTEMPTS, ReconnectRules.MIN_MAX_ATTEMPTS, ReconnectRules.MAX_MAX_ATTEMPTS,
				attempts -> Component.literal(Integer.toString(attempts)), shown.reconnectMaxAttempts(), editable, this.config::setReconnectMaxAttempts));
		Button keywords = Button.builder(Component.translatable(SettingKeys.RECONNECT_KEYWORDS),
						button -> this.minecraft.gui.setScreen(new ReconnectKeywordsScreen(this, this.config)))
				.tooltip(Tooltip.create(Component.translatable(SettingKeys.RECONNECT_KEYWORDS + SettingKeys.TOOLTIP)))
				.build();
		keywords.active = editable;
		this.list.addBig(keywords);

		this.list.addHeader(Component.translatable(SettingKeys.SECTION_JOIN_ACTIONS));
		this.list.addBig(toggle(SettingKeys.JOIN_ACTIONS, shown.joinActions(), editable, this.config::setJoinActions));
	}

	private CycleButton<ConfigMode> createModeButton(final ConfigMode mode) {
		List<ConfigMode> modes = OneConfigBridge.isAvailable()
				? List.of(ConfigMode.values())
				: List.of(ConfigMode.DISABLED, ConfigMode.CUSTOM);
		boolean oneConfigMissing = this.config.storedMode() == ConfigMode.ONECONFIG && !OneConfigBridge.isAvailable();
		return CycleButton.builder(ConfigMode::label, mode)
				.withValues(modes)
				.withTooltip(value -> Tooltip.create(oneConfigMissing && value == mode
						? Component.translatable(SettingKeys.ONECONFIG_MISSING)
						: value.description()))
				.create(Component.translatable(SettingKeys.MODE), (button, value) -> {
					this.config.setMode(value);
					// The settings below change their values and whether they can be edited, so start over.
					this.minecraft.gui.setScreen(new ServerListConfigScreen(this.lastScreen));
				});
	}

	/** An on/off button whose caption is {@code key} and whose tooltip is {@code key} with {@code .tooltip} appended. */
	private static CycleButton<Boolean> toggle(final String key, final boolean value, final boolean editable, final Consumer<Boolean> setter) {
		Tooltip tooltip = Tooltip.create(Component.translatable(key + SettingKeys.TOOLTIP));
		CycleButton<Boolean> button = CycleButton.onOffBuilder(value)
				.withTooltip(ignored -> tooltip)
				.create(Component.translatable(key), (cycleButton, newValue) -> setter.accept(newValue));
		button.active = editable;
		return button;
	}

	/** A slider with the caption and tooltip of {@link #toggle}. */
	private AbstractWidget slider(
			final String key, final int min, final int max, final IntFunction<Component> label, final int value, final boolean editable,
			final IntConsumer setter) {
		AbstractWidget slider = new OptionInstance<>(
				key,
				OptionInstance.cachedConstantTooltip(Component.translatable(key + SettingKeys.TOOLTIP)),
				(caption, shown) -> Options.genericValueLabel(caption, label.apply(shown)),
				new OptionInstance.IntRange(min, max),
				value,
				setter::accept).createButton(this.options);
		slider.active = editable;
		return slider;
	}
}
