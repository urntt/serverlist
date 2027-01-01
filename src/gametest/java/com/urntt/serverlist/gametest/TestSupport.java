package com.urntt.serverlist.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import com.urntt.serverlist.ServerListClient;
import com.urntt.serverlist.config.ConfigMode;
import com.urntt.serverlist.config.ReconnectRules;
import com.urntt.serverlist.config.ServerListConfig;
import com.urntt.serverlist.mixin.JoinMultiplayerScreenAccessor;
import com.urntt.serverlist.ui.NumberInput;
import java.io.IOException;
import java.net.ServerSocket;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Properties;
import java.util.concurrent.CompletableFuture;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.layouts.LayoutElement;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerConfigurationPacketListenerImpl;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Helpers shared by the client game tests. All coordinates are GUI coordinates.
 */
@SuppressWarnings("UnstableApiUsage")
final class TestSupport {
	static final Logger LOGGER = LoggerFactory.getLogger("serverlist-gametest");

	/** Servers saved by {@link #saveServers(ClientGameTestContext, List)} in the default tests. */
	static final List<String> NAMES = List.of("Alpha", "Bravo", "Charlie", "Delta", "Echo");

	/** GUI scale and window size of a 960x540 screen, which shows every server of the tests at once. */
	private static final int ROOMY_GUI_SCALE = 2;
	private static final int ROOMY_WINDOW_WIDTH = 1920;
	private static final int ROOMY_WINDOW_HEIGHT = 1080;

	/** Ticks to wait before a mouse press, so two presses never count as a double click. */
	private static final int CLICK_PAUSE_TICKS = 7;
	/** Distance the cursor moves per tick while dragging. */
	private static final double DRAG_STEP = 6.0;

	/** Delay of automatic reconnecting in the tests: short, but long enough to press a button before it ends. */
	static final int RECONNECT_DELAY_SECONDS = 5;

	/** Enough for an automatic reconnect with that delay and for loading the world. */
	private static final int CONNECT_TIMEOUT_TICKS = 600;

	private TestSupport() {
	}

	static void resetConfig() {
		ServerListConfig config = ServerListClient.config();
		config.setMode(ConfigMode.CUSTOM);
		config.setDragToReorder(true);
		config.setPauseMenuButton(true);
		config.setSearchBox(true);
		config.setShowPingMs(true);
		config.setFasterServerPings(true);
		config.setSkipReverseDnsForIpAddresses(true);
		config.setReconnectButton(true);
		config.setAutoReconnect(false);
		config.setReconnectDelaySeconds(RECONNECT_DELAY_SECONDS);
		config.setReconnectMaxAttempts(ReconnectRules.DEFAULT_MAX_ATTEMPTS);
		config.setReconnectKeywords(ReconnectRules.DEFAULT_KEYWORDS);
		config.setJoinActions(true);
	}

	/** Replaces the saved servers with {@code names}; each points to a closed local port. */
	static void saveServers(final ClientGameTestContext context, final List<String> names) {
		List<ServerData> servers = new ArrayList<>();
		for (int i = 0; i < names.size(); i++) {
			servers.add(new ServerData(names.get(i), "127.0.0.1:" + (i + 1), ServerData.Type.OTHER));
		}
		saveServerData(context, servers);
	}

	static void saveServerData(final ClientGameTestContext context, final List<ServerData> servers) {
		context.runOnClient(client -> {
			ServerList list = new ServerList(client);
			list.load();
			while (list.size() > 0) {
				list.remove(list.get(0));
			}
			for (ServerData server : servers) {
				list.add(server, false);
			}
			list.save();
		});
	}

	/** The saved servers' names, read back from disk. */
	static List<String> savedNames(final ClientGameTestContext context) {
		return context.computeOnClient(client -> {
			ServerList list = new ServerList(client);
			list.load();
			List<String> names = new ArrayList<>();
			for (int i = 0; i < list.size(); i++) {
				names.add(list.get(i).name);
			}
			return names;
		});
	}

	static JoinMultiplayerScreen openServerList(final ClientGameTestContext context) {
		context.setScreen(() -> new JoinMultiplayerScreen(new TitleScreen()));
		context.waitTicks(2);
		return context.computeOnClient(client -> (JoinMultiplayerScreen) client.gui.screen());
	}

	static ServerSelectionList list(final JoinMultiplayerScreen screen) {
		return ((JoinMultiplayerScreenAccessor) screen).serverlist$serverSelectionList();
	}

	/** Names of the saved servers currently shown, from top to bottom. */
	static List<String> visibleNames(final ClientGameTestContext context, final JoinMultiplayerScreen screen) {
		return context.computeOnClient(client -> list(screen).children().stream()
				.filter(ServerSelectionList.OnlineServerEntry.class::isInstance)
				.map(entry -> ((ServerSelectionList.OnlineServerEntry) entry).getServerData().name)
				.toList());
	}

	/** A point on the named server's text, away from its icon. */
	static double[] textPoint(final ClientGameTestContext context, final JoinMultiplayerScreen screen, final String name) {
		return context.computeOnClient(client -> {
			for (ServerSelectionList.Entry entry : list(screen).children()) {
				if (entry instanceof ServerSelectionList.OnlineServerEntry server && server.getServerData().name.equals(name)) {
					return new double[] {server.getContentX() + 100, server.getY() + server.getHeight() / 2.0};
				}
			}
			throw new AssertionError("Server " + name + " is not shown");
		});
	}

	/** A point on the top left (move up) or bottom left (move down) quarter of the named server's icon. */
	static double[] iconPoint(final ClientGameTestContext context, final JoinMultiplayerScreen screen, final String name, final boolean bottom) {
		return context.computeOnClient(client -> {
			for (ServerSelectionList.Entry entry : list(screen).children()) {
				if (entry instanceof ServerSelectionList.OnlineServerEntry server && server.getServerData().name.equals(name)) {
					return new double[] {server.getContentX() + 8, server.getContentY() + (bottom ? 24 : 8)};
				}
			}
			throw new AssertionError("Server " + name + " is not shown");
		});
	}

	/** A point on the right half of a saved server's icon, where a left click joins the server. */
	static double[] joinPoint(final ClientGameTestContext context, final JoinMultiplayerScreen screen, final String name) {
		double[] icon = iconPoint(context, screen, name, false);
		return new double[] {icon[0] + 16, icon[1] + 8};
	}

	static void moveCursor(final ClientGameTestContext context, final double x, final double y) {
		double[] raw = context.computeOnClient(client -> {
			Window window = client.getWindow();
			return new double[] {
				x * window.getScreenWidth() / window.getGuiScaledWidth(),
				y * window.getScreenHeight() / window.getGuiScaledHeight()
			};
		});
		context.getInput().setCursorPos(raw[0], raw[1]);
	}

	static void click(final ClientGameTestContext context, final double[] point, final int button) {
		context.waitTicks(CLICK_PAUSE_TICKS);
		moveCursor(context, point[0], point[1]);
		context.getInput().pressMouse(button);
		context.waitTick();
	}

	/** Drags with the left mouse button from {@code from} straight up or down to the height of {@code to}. */
	static void drag(final ClientGameTestContext context, final double[] from, final double[] to) {
		context.waitTicks(CLICK_PAUSE_TICKS);
		moveCursor(context, from[0], from[1]);
		context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTick();
		double y = from[1];
		while (Math.abs(to[1] - y) > DRAG_STEP) {
			y += Math.signum(to[1] - y) * DRAG_STEP;
			moveCursor(context, from[0], y);
			context.waitTick();
		}
		moveCursor(context, from[0], to[1]);
		context.waitTick();
		context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTick();
	}

	static void dragServer(final ClientGameTestContext context, final JoinMultiplayerScreen screen, final String name, final String onto) {
		drag(context, textPoint(context, screen, name), textPoint(context, screen, onto));
	}

	static Screen currentScreen(final ClientGameTestContext context) {
		return context.computeOnClient(client -> client.gui.screen());
	}

	static void assertEquals(final Object expected, final Object actual, final String what) {
		if (!expected.equals(actual)) {
			throw new AssertionError(what + ": expected " + expected + ", got " + actual);
		}
	}

	static void assertTrue(final boolean condition, final String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}

	/** Fails if any two of {@code widgets} overlap. */
	static void assertNoOverlap(final List<? extends GuiEventListener> widgets, final String where) {
		for (int i = 0; i < widgets.size(); i++) {
			for (int j = i + 1; j < widgets.size(); j++) {
				if (widgets.get(i).getRectangle().intersects(widgets.get(j).getRectangle())) {
					throw new AssertionError(where + ": " + describe(widgets.get(i)) + " overlaps " + describe(widgets.get(j)));
				}
			}
		}
	}

	static String describe(final GuiEventListener widget) {
		String label = widget instanceof AbstractWidget abstractWidget ? abstractWidget.getMessage().getString() : "";
		return widget.getClass().getSimpleName() + "('" + label + "' at " + widget.getRectangle() + ")";
	}

	/** Switches the game language and waits until the resources are reloaded. */
	static void setLanguage(final ClientGameTestContext context, final String code) {
		CompletableFuture<Void> reload = context.computeOnClient(client -> {
			client.getLanguageManager().setSelected(code);
			client.options.languageCode = code;
			return client.reloadResourcePacks();
		});
		context.waitFor(client -> reload.isDone() && client.gui.overlay() == null);
		context.waitTicks(2);
	}

	/**
	 * Enlarges the window so that every server and widget of the tests fits on screen.
	 *
	 * @return the previous window state, for {@link #restoreWindow}
	 */
	static int[] useRoomyWindow(final ClientGameTestContext context) {
		return useWindow(context, ROOMY_WINDOW_WIDTH, ROOMY_WINDOW_HEIGHT, ROOMY_GUI_SCALE);
	}

	/**
	 * Resizes the window and sets the GUI scale.
	 *
	 * @return the previous window state, for {@link #restoreWindow}
	 */
	static int[] useWindow(final ClientGameTestContext context, final int width, final int height, final int guiScale) {
		int[] previous = context.computeOnClient(client -> new int[] {
			client.getWindow().getScreenWidth(), client.getWindow().getScreenHeight(), client.options.guiScale().get()});
		context.getInput().resizeWindow(width, height);
		setGuiScale(context, guiScale);
		return previous;
	}

	static void restoreWindow(final ClientGameTestContext context, final int[] previous) {
		setGuiScale(context, previous[2]);
		context.getInput().resizeWindow(previous[0], previous[1]);
	}

	static void setGuiScale(final ClientGameTestContext context, final int scale) {
		context.runOnClient(client -> {
			client.options.guiScale().set(scale);
			client.resizeGui();
		});
		context.waitTick();
	}

	/** Clicks the first widget of the open screen that matches, with the real mouse. */
	static void clickWidget(final ClientGameTestContext context, final Predicate<AbstractWidget> matches) {
		click(context, widgetCenter(context, matches), InputConstants.MOUSE_BUTTON_LEFT);
	}

	/** Moves the cursor over the first widget of the open screen that matches, so its tooltip shows. */
	static void hoverWidget(final ClientGameTestContext context, final Predicate<AbstractWidget> matches) {
		double[] center = widgetCenter(context, matches);
		moveCursor(context, center[0], center[1]);
		context.waitTicks(2);
	}

	/** Scrolls the list that holds the first matching widget until the widget is visible, if it is in a list. */
	private static void scrollTo(final ClientGameTestContext context, final Predicate<AbstractWidget> matches) {
		context.runOnClient(client -> {
			for (GuiEventListener child : client.gui.screen().children()) {
				if (child instanceof AbstractSelectionList<?> list) {
					for (GuiEventListener entry : list.children()) {
						List<AbstractWidget> widgets = new ArrayList<>();
						collect(List.of(entry), widgets);
						if (widgets.stream().anyMatch(matches)) {
							int y = ((LayoutElement) entry).getY();
							if (y < list.getY() || y + ((LayoutElement) entry).getHeight() > list.getBottom()) {
								list.setScrollAmount(list.scrollAmount() + y - list.getY());
							}
							return;
						}
					}
				}
			}
		});
		// Rows position their widgets while rendering.
		context.waitTick();
	}

	/** The center, in GUI coordinates, of the first widget of the open screen that matches. */
	static double[] widgetCenter(final ClientGameTestContext context, final Predicate<AbstractWidget> matches) {
		scrollTo(context, matches);
		return context.computeOnClient(client -> {
			AbstractWidget widget = widgets(client).stream()
					.filter(matches)
					.findFirst()
					.orElseThrow(() -> new AssertionError("no matching widget on the screen"));
			return new double[] {widget.getX() + widget.getWidth() / 2.0, widget.getY() + widget.getHeight() / 2.0};
		});
	}

	static List<AbstractWidget> widgets(final Minecraft client) {
		Screen screen = Objects.requireNonNull(client.gui.screen(), "no screen is open");
		List<AbstractWidget> widgets = new ArrayList<>();
		collect(screen.children(), widgets);
		return widgets;
	}

	private static void collect(final List<? extends GuiEventListener> listeners, final List<AbstractWidget> widgets) {
		for (GuiEventListener listener : listeners) {
			if (listener instanceof AbstractWidget widget) {
				widgets.add(widget);
			}
			if (listener instanceof ContainerEventHandler container) {
				collect(container.children(), widgets);
			}
		}
	}

	/** The first widget of the open screen with this text; fails if there is none. */
	static AbstractWidget widget(final Minecraft client, final Component message) {
		return widgets(client).stream()
				.filter(widget -> widget.getMessage().getString().equals(message.getString()))
				.findFirst()
				.orElseThrow(() -> new AssertionError("no widget '" + message.getString() + "' on " + client.gui.screen()));
	}

	static boolean hasWidget(final ClientGameTestContext context, final Component message) {
		return context.computeOnClient(client -> widgets(client).stream()
				.anyMatch(widget -> widget.getMessage().getString().equals(message.getString())));
	}

	/** Clicks the first button of the open screen with this text, with the real mouse. */
	static void clickButton(final ClientGameTestContext context, final Component message) {
		clickWidget(context, widget -> widget instanceof AbstractButton && widget.getMessage().getString().equals(message.getString()));
	}

	/** The number settings of the open screen, from top to bottom. */
	static List<NumberInput> numberInputs(final Minecraft client) {
		return widgets(client).stream().filter(NumberInput.class::isInstance).map(NumberInput.class::cast).toList();
	}

	/** The slider of the number setting with this index. */
	static AbstractSliderButton slider(final Minecraft client, final int index) {
		return (AbstractSliderButton) numberInputs(client).get(index).children().getFirst();
	}

	/** Replaces the text of the number setting with this index like a player, and returns what its slider then shows. */
	static String typeNumber(final ClientGameTestContext context, final int index, final String text) {
		EditBox box = context.computeOnClient(client -> (EditBox) numberInputs(client).get(index).children().getLast());
		clickWidget(context, widget -> widget == box);
		context.getInput().pressKey(InputConstants.KEY_END);
		for (int i = context.computeOnClient(client -> box.getValue().length()); i > 0; i--) {
			context.getInput().pressKey(InputConstants.KEY_BACKSPACE);
		}
		context.getInput().typeChars(text);
		context.waitTick();
		assertEquals(text, context.computeOnClient(client -> box.getValue()), "text of the number setting");
		return context.computeOnClient(client -> slider(client, index).getMessage().getString());
	}

	/** Moves the cursor to the corner, away from every widget, and takes a screenshot. */
	static void screenshot(final ClientGameTestContext context, final String name) {
		moveCursor(context, 0, 0);
		context.waitTick();
		context.takeScreenshot(name);
	}

	/**
	 * Starts a dedicated server on a free port. Its watchdog is off: the tests run the server in step with the client, so
	 * where rendering is slow the server falls behind real time, and the watchdog would stop it as if it had hung.
	 */
	static TestDedicatedServerContext createServer(final ClientGameTestContext context) {
		Properties properties = new Properties();
		properties.setProperty("server-port", Integer.toString(freePort()));
		properties.setProperty("max-tick-time", "-1");
		return context.worldBuilder().createServer(properties);
	}

	static ServerData serverData(final TestDedicatedServerContext server) {
		return new ServerData("Local", "127.0.0.1:" + server.computeOnServer(MinecraftServer::getPort), ServerData.Type.OTHER);
	}

	/** Joins {@code server} the way the server list does and waits until the world is shown. */
	static void join(final ClientGameTestContext context, final ServerData server) {
		connect(context, server);
		waitForWorld(context);
	}

	static void connect(final ClientGameTestContext context, final ServerData server) {
		context.runOnClient(client -> ConnectScreen.startConnecting(
				new TitleScreen(), client, ServerAddress.parseString(server.ip), server, false, null));
	}

	/** Waits until a world is shown and returns the ticks it took. */
	static int waitForWorld(final ClientGameTestContext context) {
		return context.waitFor(client -> client.level != null && client.player != null && client.gui.screen() == null, CONNECT_TIMEOUT_TICKS);
	}

	/** Kicks every player with {@code reason} and waits for the screen that shows it. */
	static void kick(final ClientGameTestContext context, final TestDedicatedServerContext server, final String reason) {
		server.runOnServer(minecraftServer -> List.copyOf(minecraftServer.getPlayerList().getPlayers())
				.forEach(player -> player.connection.disconnect(Component.literal(reason))));
		context.waitForScreen(DisconnectedScreen.class);
		context.waitTick();
	}

	/** What the client sees when a proxy moves the player: back to the configuration phase, then a new world. */
	static void movePlayer(final ClientGameTestContext context, final TestDedicatedServerContext server) {
		ClientLevel previous = context.computeOnClient(client -> client.level);
		server.runOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().connection.switchToConfig());
		server.waitFor(minecraftServer -> configuring(minecraftServer) != null);
		server.runOnServer(minecraftServer -> configuring(minecraftServer).returnToWorld());
		context.waitFor(client -> client.level != null && client.level != previous, CONNECT_TIMEOUT_TICKS);
		waitForWorld(context);
	}

	private static ServerConfigurationPacketListenerImpl configuring(final MinecraftServer server) {
		return server.getConnection().getConnections().stream()
				.map(connection -> connection.getPacketListener())
				.filter(ServerConfigurationPacketListenerImpl.class::isInstance)
				.map(ServerConfigurationPacketListenerImpl.class::cast)
				.findFirst()
				.orElse(null);
	}

	static int freePort() {
		try (ServerSocket socket = new ServerSocket(0)) {
			return socket.getLocalPort();
		} catch (IOException e) {
			throw new AssertionError("Could not find a free port", e);
		}
	}
}
