package com.urntt.serverlist.automation;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import org.jspecify.annotations.Nullable;

/**
 * One connection to a server that the player (or automatic reconnecting) asked for, from the moment the client starts
 * connecting until the player is back in the menus.
 *
 * <p>Vanilla forgets the server as soon as the connection is lost, so this is what remembers which server to reconnect
 * to. A session outlives the connection: it is still current on the screen that shows why the connection was lost.
 * Being sent to another server, by a transfer or by a proxy, stays in the same session.
 */
public final class ServerSession {
	/** A session this long, one minute, counts as stable: automatic attempts before it no longer count. */
	public static final int STABLE_TICKS = SharedConstants.TICKS_PER_MINUTE;

	private static @Nullable ServerSession current;
	/** The attempt number of the session that {@link #reconnect} is about to start. */
	private static int startingAttempt;

	private final ServerData server;
	private final int attempt;
	private int onlineTicks;
	private boolean automaticStopped;

	private ServerSession(final ServerData server, final int attempt) {
		this.server = server;
		this.attempt = attempt;
	}

	public static void register() {
		// Singleplayer worlds and Realms do not connect through the connect screen, so they never start a session.
		ClientPlayConnectionEvents.JOIN.register((listener, sender, client) -> {
			ServerData server = listener.getServerData();
			if (server == null || server.isRealm()) {
				current = null;
			}
		});
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (client.level == null && (screen instanceof TitleScreen || screen instanceof JoinMultiplayerScreen)) {
				current = null;
			}
		});
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (current != null && client.level != null) {
				current.onlineTicks++;
			}
		});
	}

	/** Called when the client starts connecting to {@code server}, except when a server transfers the player. */
	public static void start(final ServerData server) {
		current = new ServerSession(server, startingAttempt);
	}

	/** The current session, or {@code null} in the menus, in singleplayer worlds and in Realms. */
	public static @Nullable ServerSession current() {
		return current;
	}

	/**
	 * Connects to this session's server again, at its saved address.
	 *
	 * @param parent    the screen to return to if the player cancels
	 * @param automatic whether this is an automatic attempt rather than the player's own decision
	 */
	public void reconnect(final Minecraft minecraft, final Screen parent, final boolean automatic) {
		startingAttempt = automatic ? this.nextAttempt() : 0;
		try {
			ConnectScreen.startConnecting(parent, minecraft, ServerAddress.parseString(this.server.ip), this.server, false, null);
		} finally {
			startingAttempt = 0;
		}
	}

	/**
	 * Applies per-server settings that were changed while this session is running, because the server list edits its own
	 * copy of the server.
	 *
	 * @param name the server's name before the change
	 * @param ip   the server's address before the change
	 */
	static void serverChanged(final String name, final String ip, final ServerAutomation automation) {
		if (current != null && current.server.name.equals(name) && current.server.ip.equals(ip)) {
			automation.applyTo(current.server);
		}
	}

	public ServerData server() {
		return this.server;
	}

	/** Whether automatic reconnecting started this session. */
	public boolean automatic() {
		return this.attempt > 0;
	}

	/** The player does not want another automatic attempt to follow the one that is connecting. */
	public void stopAutomatic() {
		this.automaticStopped = true;
	}

	/** Whether the player stopped the current row of automatic attempts, which a stable session ends as well. */
	public boolean automaticStopped() {
		return this.automaticStopped && !this.stable();
	}

	/** The number, counted from 1, of the next automatic attempt in a row without a stable session in between. */
	public int nextAttempt() {
		return (this.stable() ? 0 : this.attempt) + 1;
	}

	private boolean stable() {
		return this.onlineTicks >= STABLE_TICKS;
	}
}
