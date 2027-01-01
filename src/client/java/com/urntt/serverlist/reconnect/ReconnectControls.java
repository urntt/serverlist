package com.urntt.serverlist.reconnect;

import com.urntt.serverlist.ServerListClient;
import com.urntt.serverlist.automation.ServerAutomation;
import com.urntt.serverlist.automation.ServerSession;
import com.urntt.serverlist.config.ReconnectRules;
import com.urntt.serverlist.config.Seconds;
import com.urntt.serverlist.config.ServerListSettings;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * The Reconnect button on the screen that shows why the connection to a server was lost, and the countdown of
 * automatic reconnecting.
 *
 * <p>Automatic reconnecting starts when it is on, for the server or for all servers, and the disconnect reason contains
 * one of the keywords. The same applies when an attempt fails, so it also ends when the server answers with another
 * reason, such as a ban, and in any case after the set number of attempts in a row.
 *
 * <p>With a short delay the screen is gone before the player can press its button, so Escape stops automatic
 * reconnecting too, both here and while an attempt is connecting.
 */
public final class ReconnectControls {
	public static final Component RECONNECT = Component.translatable("serverlist.reconnect");
	public static final Component STOP = Component.translatable("serverlist.reconnect.stop");
	private static final Component STOP_TOOLTIP = Component.translatable("serverlist.reconnect.stop.tooltip");
	public static final Component STOPPED = Component.translatable("serverlist.reconnect.stopped");
	private static final String COUNTDOWN_KEY = "serverlist.reconnect.countdown";
	private static final String GAVE_UP_KEY = "serverlist.reconnect.gaveUp";
	/** Width of the buttons vanilla puts on the screen. */
	private static final int BUTTON_WIDTH = 200;

	private final Minecraft minecraft;
	private final ServerSession session;
	private final Screen parent;
	private final int maxAttempts;
	private final Button reconnectButton;
	private final @Nullable Button stopButton;
	/** Whether an automatic attempt follows once the countdown ends. */
	private boolean attemptPlanned;
	private long countdownTicks;

	private ReconnectControls(
			final Minecraft minecraft, final ServerSession session, final Screen parent, final ServerListSettings settings, final boolean automatic) {
		this.minecraft = minecraft;
		this.session = session;
		this.parent = parent;
		this.maxAttempts = settings.reconnectMaxAttempts();
		boolean attemptsLeft = ReconnectRules.allowsAttempt(this.maxAttempts, session.nextAttempt());
		this.attemptPlanned = automatic && attemptsLeft && !session.automaticStopped();
		this.countdownTicks = Seconds.toTicks(settings.reconnectDelaySeconds());
		this.reconnectButton = Button.builder(RECONNECT, button -> this.reconnect()).width(BUTTON_WIDTH).build();
		this.stopButton = automatic
				? Button.builder(STOP, button -> this.stop()).width(BUTTON_WIDTH).tooltip(Tooltip.create(STOP_TOOLTIP)).build()
				: null;
		if (automatic && session.automaticStopped()) {
			this.endAutomatic(STOPPED);
		} else if (automatic && !attemptsLeft) {
			this.endAutomatic(Component.translatable(GAVE_UP_KEY, this.maxAttempts));
		}
		this.updateLabel();
	}

	public static void register() {
		// Fabric resets a screen's events whenever it is shown or resized, so attach the tick every time.
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (screen instanceof DisconnectedScreenExt ext && ext.serverlist$reconnectControls() != null) {
				ReconnectControls controls = ext.serverlist$reconnectControls();
				ScreenEvents.afterTick(screen).register(ticked -> controls.tick());
				ScreenKeyboardEvents.afterKeyPress(screen).register((pressed, event) -> {
					if (event.isEscape() && controls.attemptPlanned) {
						controls.stop();
					}
				});
			} else if (screen instanceof ConnectScreen) {
				ScreenKeyboardEvents.afterKeyPress(screen).register((pressed, event) -> {
					ServerSession session = ServerSession.current();
					if (event.isEscape() && session != null && session.automatic()) {
						session.stopAutomatic();
					}
				});
			}
		});
	}

	/**
	 * Adds the controls to {@code layout} if the lost connection was one the player can reconnect to.
	 *
	 * @param parent the screen the player returns to
	 * @param reason why the connection was lost
	 * @return the controls, or {@code null} if the screen stays like vanilla's
	 */
	public static @Nullable ReconnectControls addTo(
			final LinearLayout layout, final Minecraft minecraft, final Screen parent, final Component reason) {
		ServerSession session = ServerSession.current();
		ServerListSettings settings = ServerListClient.settings();
		if (session == null || !settings.enabled()) {
			return null;
		}
		boolean automatic = ServerAutomation.of(session.server()).reconnect().resolve(settings.autoReconnect())
				&& settings.reconnectMaxAttempts() != 0
				&& ReconnectKeywords.matches(reason, settings.reconnectKeywords());
		if (!automatic && !settings.reconnectButton()) {
			return null;
		}

		ReconnectControls controls = new ReconnectControls(minecraft, session, parent, settings, automatic);
		layout.addChild(controls.reconnectButton);
		if (controls.stopButton != null) {
			layout.addChild(controls.stopButton);
		}
		return controls;
	}

	private void tick() {
		if (this.attemptPlanned) {
			if (--this.countdownTicks <= 0) {
				this.reconnect();
			} else {
				this.updateLabel();
			}
		}
	}

	/** Pressing the button during the countdown makes the planned attempt right away. */
	private void reconnect() {
		boolean automatic = this.attemptPlanned;
		this.attemptPlanned = false;
		this.session.reconnect(this.minecraft, this.parent, automatic);
	}

	private void stop() {
		this.attemptPlanned = false;
		this.endAutomatic(STOPPED);
		this.updateLabel();
	}

	/** Turns the stop button into a note that says why no further attempt follows. */
	private void endAutomatic(final Component note) {
		if (this.stopButton != null) {
			this.stopButton.active = false;
			this.stopButton.setMessage(note);
		}
	}

	private void updateLabel() {
		this.reconnectButton.setMessage(this.attemptPlanned
				? Component.translatable(COUNTDOWN_KEY,
						Math.ceilDiv(this.countdownTicks, SharedConstants.TICKS_PER_SECOND), this.session.nextAttempt(),
						ReconnectRules.maxAttemptsLabel(this.maxAttempts))
				: RECONNECT);
	}
}
