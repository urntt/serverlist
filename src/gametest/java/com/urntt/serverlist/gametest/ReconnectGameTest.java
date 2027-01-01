package com.urntt.serverlist.gametest;

import static com.urntt.serverlist.gametest.TestSupport.LOGGER;
import static com.urntt.serverlist.gametest.TestSupport.assertEquals;
import static com.urntt.serverlist.gametest.TestSupport.assertTrue;
import static com.urntt.serverlist.gametest.TestSupport.clickButton;
import static com.urntt.serverlist.gametest.TestSupport.kick;

import com.mojang.blaze3d.platform.InputConstants;
import com.urntt.serverlist.ServerListClient;
import com.urntt.serverlist.automation.JoinTrigger;
import com.urntt.serverlist.automation.ReconnectOverride;
import com.urntt.serverlist.automation.ServerAutomation;
import com.urntt.serverlist.automation.ServerSession;
import com.urntt.serverlist.config.ConfigMode;
import com.urntt.serverlist.config.ReconnectRules;
import com.urntt.serverlist.gametest.mixin.ServerSessionAccessor;
import com.urntt.serverlist.reconnect.DisconnectedScreenExt;
import com.urntt.serverlist.reconnect.ReconnectControls;
import com.urntt.serverlist.reconnect.ReconnectKeywords;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.ChannelPromise;
import io.netty.channel.embedded.EmbeddedChannel;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.minecraft.SharedConstants;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.Connection;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;

/**
 * The Reconnect button and automatic reconnecting: which disconnect reasons it acts on, the countdown, the limit of
 * attempts and when they count from the start again, and the switches that turn it off.
 */
@SuppressWarnings("UnstableApiUsage")
public final class ReconnectGameTest implements FabricClientGameTest {
	private static final String RESTART = "Server is RESTARTING";
	private static final String BAN = "You are banned from this server";
	private static final int DELAY_TICKS = TestSupport.RECONNECT_DELAY_SECONDS * SharedConstants.TICKS_PER_SECOND;
	/** Longer than the countdown, to see that nothing happens. */
	private static final int NOTHING_HAPPENS_TICKS = DELAY_TICKS + 20;
	private static final int ACCEPT_TIMEOUT_MILLIS = 10_000;

	@Override
	public void runTest(final ClientGameTestContext context) {
		TestSupport.resetConfig();
		testKeywords(context);
		testReasonStoredBeforeClosing();
		try (TestDedicatedServerContext server = TestSupport.createServer(context)) {
			ServerData data = TestSupport.serverData(server);
			testAutomaticReconnect(context, server, data);
			testOtherReason(context, server, data);
			testStop(context, server);
			testServerOverride(context, server, data);
			testAtOnce(context, server, data);
			testSwitches(context);
		}
		testGivesUp(context);
		testUnlimited(context);
		TestSupport.resetConfig();
		try {
			testClosedByServer(context);
			testStopWhileConnecting(context);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		TestSupport.resetConfig();
		context.setScreen(TitleScreen::new);
	}

	private static void testKeywords(final ClientGameTestContext context) {
		context.runOnClient(client -> {
			assertMatches(true, Component.literal(RESTART));
			assertMatches(true, Component.literal("§cThe server closed the\n connection"), "SERVER  closed the connection");
			assertMatches(true, Component.literal("Server ").append(Component.literal("reboot").append(" soon")), "server reboot soon");
			assertMatches(true, Component.translatable("disconnect.genericReason", "Internal Exception: java.net.SocketException: Connection reset"));
			assertMatches(true, Component.translatable("disconnect.genericReason", Component.translatable("disconnect.timeout")));
			assertMatches(true, Component.literal("服务器正在重启"));
			// Too few arguments must not crash the screen.
			assertMatches(false, Component.translatable("disconnect.genericReason"));
			assertMatches(false, Component.literal(BAN));
			assertMatches(false, Component.literal(BAN), "§c");
			assertMatches(false, Component.translatable("multiplayer.disconnect.kicked"));
			assertMatches(false, Component.translatable("multiplayer.disconnect.duplicate_login"));
		});
	}

	private static void assertMatches(final boolean expected, final Component reason, final String... keywords) {
		List<String> searched = keywords.length == 0 ? ReconnectRules.DEFAULT_KEYWORDS : List.of(keywords);
		assertEquals(expected, ReconnectKeywords.matches(reason, searched), "keyword match for '" + reason.getString() + "'");
	}

	/**
	 * The disconnect reason is known by the time the connection closes. Otherwise the main thread can notice the closed
	 * connection first and show a generic reason, which matches no keyword.
	 */
	private static void testReasonStoredBeforeClosing() {
		Connection connection = new Connection(PacketFlow.CLIENTBOUND);
		AtomicReference<DisconnectionDetails> atClose = new AtomicReference<>();
		EmbeddedChannel channel = new EmbeddedChannel(new ChannelOutboundHandlerAdapter() {
			@Override
			public void close(final ChannelHandlerContext context, final ChannelPromise promise) throws Exception {
				atClose.set(connection.getDisconnectionDetails());
				super.close(context, promise);
			}
		}, connection);
		assertTrue(connection.isConnected(), "the test connection is not open");
		connection.disconnect(Component.literal(RESTART));
		assertTrue(!channel.isOpen(), "the test connection is still open");
		assertTrue(atClose.get() != null && atClose.get().reason().getString().equals(RESTART), "the connection closes before it knows the reason");
		assertEquals(RESTART, connection.getDisconnectionDetails().reason().getString(), "reason after closing");
	}

	/**
	 * After a restart the client waits for the countdown and joins again. Attempts add up until the player stayed on the
	 * server for a minute.
	 */
	private static void testAutomaticReconnect(final ClientGameTestContext context, final TestDedicatedServerContext server, final ServerData data) {
		ServerListClient.config().setAutoReconnect(true);
		TestSupport.join(context, data);
		assertTrue(!automatic(context), "a join by the player counts as automatic");

		kick(context, server, RESTART);
		assertCountdown(context, 1, ReconnectRules.DEFAULT_MAX_ATTEMPTS);
		int ticks = TestSupport.waitForWorld(context);
		LOGGER.info("Reconnected automatically {} ticks after the countdown of {} ticks started", ticks, DELAY_TICKS);
		assertTrue(ticks >= DELAY_TICKS - 5, "reconnected after " + ticks + " ticks, before the countdown ended");
		assertTrue(automatic(context), "the automatic reconnect does not count as automatic");

		kick(context, server, RESTART);
		assertCountdown(context, 2, ReconnectRules.DEFAULT_MAX_ATTEMPTS);
		clickReconnect(context);
		int clicked = TestSupport.waitForWorld(context);
		LOGGER.info("Reconnected {} ticks after pressing the button during the countdown", clicked);
		assertTrue(clicked < DELAY_TICKS, "pressing the button waited for the countdown");

		// Skip most of the minute; the rest has to count by itself.
		context.runOnClient(client -> ((ServerSessionAccessor) (Object) ServerSession.current())
				.serverlistGametest$setOnlineTicks(ServerSession.STABLE_TICKS - 5));
		context.waitTicks(10);
		kick(context, server, RESTART);
		assertCountdown(context, 1, ReconnectRules.DEFAULT_MAX_ATTEMPTS);
		clickReconnect(context);
		TestSupport.waitForWorld(context);
	}

	/** A reason without a keyword only offers the button. */
	private static void testOtherReason(final ClientGameTestContext context, final TestDedicatedServerContext server, final ServerData data) {
		kick(context, server, BAN);
		assertNoCountdown(context, "after a ban");
		assertTrue(!TestSupport.hasWidget(context, ReconnectControls.STOP), "the screen offers to stop automatic reconnecting after a ban");
		context.waitTicks(NOTHING_HAPPENS_TICKS);
		assertNoCountdown(context, "some time after a ban");

		clickReconnect(context);
		TestSupport.waitForWorld(context);
		assertTrue(!automatic(context), "a reconnect by the player counts as automatic");
	}

	private static void testStop(final ClientGameTestContext context, final TestDedicatedServerContext server) {
		kick(context, server, RESTART);
		assertCountdown(context, 1, ReconnectRules.DEFAULT_MAX_ATTEMPTS);
		clickButton(context, ReconnectControls.STOP);
		assertNoCountdown(context, "after stopping");
		assertEnded(context, ReconnectControls.STOPPED);
		context.waitTicks(NOTHING_HAPPENS_TICKS);
		assertNoCountdown(context, "some time after stopping");
		clickReconnect(context);
		TestSupport.waitForWorld(context);
		assertTrue(!automatic(context), "a reconnect after stopping counts as automatic");
	}

	/** A server's own choice wins over the setting, in both directions. */
	private static void testServerOverride(final ClientGameTestContext context, final TestDedicatedServerContext server, final ServerData data) {
		override(context, data, ReconnectOverride.OFF);
		kick(context, server, RESTART);
		assertNoCountdown(context, "for a server with automatic reconnecting off");
		clickReconnect(context);
		TestSupport.waitForWorld(context);

		ServerListClient.config().setAutoReconnect(false);
		override(context, data, ReconnectOverride.FOLLOW);
		kick(context, server, RESTART);
		assertNoCountdown(context, "with automatic reconnecting off");
		clickReconnect(context);
		TestSupport.waitForWorld(context);

		override(context, data, ReconnectOverride.ON);
		kick(context, server, BAN);
		assertNoCountdown(context, "for a ban from a server with automatic reconnecting on");
		clickReconnect(context);
		TestSupport.waitForWorld(context);
		kick(context, server, RESTART);
		assertCountdown(context, 1, ReconnectRules.DEFAULT_MAX_ATTEMPTS);
		override(context, data, ReconnectOverride.FOLLOW);
	}

	/**
	 * Without a delay, the client reconnects within the tick that shows the disconnected screen. With no attempts allowed,
	 * it never does.
	 */
	private static void testAtOnce(final ClientGameTestContext context, final TestDedicatedServerContext server, final ServerData data) {
		clickReconnect(context);
		TestSupport.waitForWorld(context);
		ServerListClient.config().setAutoReconnect(true);
		ServerListClient.config().setReconnectDelaySeconds(0);
		server.runOnServer(minecraftServer -> List.copyOf(minecraftServer.getPlayerList().getPlayers())
				.forEach(player -> player.connection.disconnect(Component.literal(RESTART))));
		int ticks = context.waitFor(client -> automatic());
		LOGGER.info("Reconnecting {} ticks after the server kicked the player, with a delay of 0 s", ticks);
		assertTrue(ticks < DELAY_TICKS / 2, "a delay of 0 s waited for " + ticks + " ticks");
		TestSupport.waitForWorld(context);

		ServerListClient.config().setReconnectDelaySeconds(TestSupport.RECONNECT_DELAY_SECONDS);
		ServerListClient.config().setReconnectMaxAttempts(0);
		kick(context, server, RESTART);
		assertNoCountdown(context, "with no attempts allowed");
		assertTrue(!TestSupport.hasWidget(context, ReconnectControls.STOP), "the screen offers to stop automatic reconnecting with no attempts allowed");
		ServerListClient.config().setReconnectMaxAttempts(ReconnectRules.DEFAULT_MAX_ATTEMPTS);
		ServerListClient.config().setAutoReconnect(false);
	}

	private static void override(final ClientGameTestContext context, final ServerData data, final ReconnectOverride override) {
		context.runOnClient(client -> new ServerAutomation(override, JoinTrigger.EVERY_JOIN, List.of()).applyTo(data));
	}

	/** Without the setting, in disabled mode, and without a server to go back to, the screen is vanilla's. */
	private static void testSwitches(final ClientGameTestContext context) {
		assertTrue(openDisconnected(context) != null, "the screen has no Reconnect button");
		ServerListClient.config().setReconnectButton(false);
		assertTrue(openDisconnected(context) == null, "the screen has a Reconnect button although it is turned off");
		ServerListClient.config().setAutoReconnect(true);
		assertTrue(openDisconnected(context) != null, "automatic reconnecting shows no countdown while the button is turned off");
		ServerListClient.config().setReconnectButton(true);
		ServerListClient.config().setMode(ConfigMode.DISABLED);
		assertTrue(openDisconnected(context) == null, "the screen has a Reconnect button in disabled mode");
		ServerListClient.config().setMode(ConfigMode.CUSTOM);

		// Back in the menus there is no server left to reconnect to, for example after leaving a singleplayer world.
		context.setScreen(TitleScreen::new);
		assertTrue(openDisconnected(context) == null, "the screen has a Reconnect button without a server");
	}

	private static ReconnectControls openDisconnected(final ClientGameTestContext context) {
		context.setScreen(() -> new DisconnectedScreen(new TitleScreen(), Component.translatable("disconnect.lost"), Component.literal(RESTART)));
		context.waitTick();
		return context.computeOnClient(client -> ((DisconnectedScreenExt) client.gui.screen()).serverlist$reconnectControls());
	}

	/** While the server is down, attempts stop at the limit. The player's own attempt starts counting again. */
	private static void testGivesUp(final ClientGameTestContext context) {
		ServerListClient.config().setAutoReconnect(true);
		ServerListClient.config().setReconnectMaxAttempts(2);
		TestSupport.connect(context, new ServerData("Offline", "127.0.0.1:" + TestSupport.freePort(), ServerData.Type.OTHER));
		waitForNewDisconnectedScreen(context, null);
		assertCountdown(context, 1, 2);
		Screen first = TestSupport.currentScreen(context);
		waitForNewDisconnectedScreen(context, first);
		assertCountdown(context, 2, 2);
		Screen second = TestSupport.currentScreen(context);
		clickReconnect(context);
		waitForNewDisconnectedScreen(context, second);
		assertNoCountdown(context, "after the last attempt");
		assertEnded(context, Component.translatable("serverlist.reconnect.gaveUp", 2));
		TestSupport.screenshot(context, "disconnected_gave_up");

		Screen third = TestSupport.currentScreen(context);
		clickReconnect(context);
		waitForNewDisconnectedScreen(context, third);
		assertCountdown(context, 1, 2);
	}

	/**
	 * Without a limit and a delay, attempts go on for longer than the slider allows, until the player presses Escape.
	 * The player's own attempt starts again.
	 */
	private static void testUnlimited(final ClientGameTestContext context) {
		Component unlimited = Component.translatable("options.serverlist.unlimited");
		ServerListClient.config().setReconnectMaxAttempts(-1);
		ServerData offline = new ServerData("Offline", "127.0.0.1:" + TestSupport.freePort(), ServerData.Type.OTHER);
		TestSupport.connect(context, offline);
		waitForNewDisconnectedScreen(context, null);
		assertCountdown(context, 1, unlimited);
		TestSupport.screenshot(context, "disconnected_unlimited");
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTick();
		assertNoCountdown(context, "after pressing Escape");
		assertEnded(context, ReconnectControls.STOPPED);

		ServerListClient.config().setReconnectDelaySeconds(0);
		int beyond = ReconnectRules.MAX_ATTEMPTS.sliderMax() + 5;
		clickReconnect(context);
		int ticks = context.waitFor(client -> ServerSession.current() != null && ServerSession.current().nextAttempt() > beyond, 60 * beyond);
		LOGGER.info("Made {} attempts without a delay in {} ticks", beyond, ticks);
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		Screen last = assertStopped(context, "between attempts without a delay");
		ServerListClient.config().setReconnectDelaySeconds(TestSupport.RECONNECT_DELAY_SECONDS);
		clickReconnect(context);
		waitForNewDisconnectedScreen(context, last);
		assertCountdown(context, 1, unlimited);
	}

	/** A server that crashes closes the connection without a reason, which vanilla shows as "Disconnected". */
	private static void testClosedByServer(final ClientGameTestContext context) throws IOException {
		ServerListClient.config().setAutoReconnect(true);
		try (ServerSocket silent = new ServerSocket(0)) {
			silent.setSoTimeout(ACCEPT_TIMEOUT_MILLIS);
			TestSupport.connect(context, new ServerData("Silent", "127.0.0.1:" + silent.getLocalPort(), ServerData.Type.OTHER));
			closeWithoutReason(context, silent);
			context.waitForScreen(DisconnectedScreen.class);
			context.waitTick();
			assertTrue(TestSupport.hasWidget(context, Component.translatable("disconnect.endOfStream")), "the screen does not show why the connection ended");
			assertCountdown(context, 1, ReconnectRules.DEFAULT_MAX_ATTEMPTS);
		}
	}

	private static void closeWithoutReason(final ClientGameTestContext context, final ServerSocket server) throws IOException {
		try (Socket connection = server.accept()) {
			context.waitTicks(10);
			// With unread data left, closing would reset the connection instead of ending it.
			connection.getInputStream().skipNBytes(connection.getInputStream().available());
		}
	}

	/** Escape also works while an attempt is connecting, here to a server that answers nothing. */
	private static void testStopWhileConnecting(final ClientGameTestContext context) throws IOException {
		ServerListClient.config().setReconnectDelaySeconds(0);
		try (ServerSocket silent = new ServerSocket(0)) {
			silent.setSoTimeout(ACCEPT_TIMEOUT_MILLIS);
			TestSupport.connect(context, new ServerData("Silent", "127.0.0.1:" + silent.getLocalPort(), ServerData.Type.OTHER));
			closeWithoutReason(context, silent);
			context.waitFor(client -> client.gui.screen() instanceof ConnectScreen && automatic());
			try (Socket attempt = silent.accept()) {
				context.waitTicks(10);
				assertTrue(attempt.isConnected() && TestSupport.currentScreen(context) instanceof ConnectScreen, "the attempt ended by itself");
				context.getInput().pressKey(InputConstants.KEY_ESCAPE);
				context.waitTicks(10);
				assertTrue(TestSupport.currentScreen(context) instanceof ConnectScreen, "Escape ended the attempt instead of the ones after it");
			}
			assertStopped(context, "while connecting");
		}
	}

	private static Screen assertStopped(final ClientGameTestContext context, final String when) {
		context.waitForScreen(DisconnectedScreen.class);
		Screen last = TestSupport.currentScreen(context);
		context.waitTicks(NOTHING_HAPPENS_TICKS);
		assertEquals(last, TestSupport.currentScreen(context), "screen some time after pressing Escape " + when);
		assertNoCountdown(context, "after pressing Escape " + when);
		assertEnded(context, ReconnectControls.STOPPED);
		return last;
	}

	private static void waitForNewDisconnectedScreen(final ClientGameTestContext context, final Screen previous) {
		context.waitFor(client -> client.gui.screen() instanceof DisconnectedScreen && client.gui.screen() != previous, 2 * DELAY_TICKS + 200);
		context.waitTick();
	}

	/** Clicks the first of the mod's buttons, whatever its label currently is. */
	private static void clickReconnect(final ClientGameTestContext context) {
		String label = context.computeOnClient(client -> TestSupport.widgets(client).stream()
				.map(widget -> widget.getMessage().getString())
				.filter(text -> text.equals(ReconnectControls.RECONNECT.getString()) || text.startsWith("Reconnecting in "))
				.findFirst()
				.orElseThrow(() -> new AssertionError("the screen has no Reconnect button")));
		// The countdown can change between finding and clicking the button.
		TestSupport.clickWidget(context, widget -> widget.getMessage().getString().startsWith(label.substring(0, "Reconnect".length())));
	}

	private static void assertCountdown(final ClientGameTestContext context, final int attempt, final Object maxAttempts) {
		Component expected = Component.translatable("serverlist.reconnect.countdown", TestSupport.RECONNECT_DELAY_SECONDS, attempt, maxAttempts);
		String shown = context.computeOnClient(client -> TestSupport.widgets(client).stream()
				.map(widget -> widget.getMessage().getString()).toList().toString());
		assertTrue(TestSupport.hasWidget(context, expected), "expected the countdown '" + expected.getString() + "', got " + shown);
		assertTrue(TestSupport.hasWidget(context, ReconnectControls.STOP), "the countdown cannot be stopped: " + shown);
	}

	private static void assertNoCountdown(final ClientGameTestContext context, final String when) {
		assertTrue(TestSupport.currentScreen(context) instanceof DisconnectedScreen, "the disconnected screen is not shown " + when);
		assertTrue(TestSupport.hasWidget(context, ReconnectControls.RECONNECT), "no plain Reconnect button " + when);
	}

	/** The stop button turned into a note that says why no attempt follows. */
	private static void assertEnded(final ClientGameTestContext context, final Component note) {
		assertTrue(!context.computeOnClient(client -> TestSupport.widget(client, note).active), "'" + note.getString() + "' can be pressed");
	}

	private static boolean automatic(final ClientGameTestContext context) {
		return context.computeOnClient(client -> automatic());
	}

	private static boolean automatic() {
		return ServerSession.current() != null && ServerSession.current().automatic();
	}
}
