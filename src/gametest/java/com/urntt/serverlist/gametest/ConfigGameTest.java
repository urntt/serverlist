package com.urntt.serverlist.gametest;

import static com.urntt.serverlist.gametest.TestSupport.LOGGER;
import static com.urntt.serverlist.gametest.TestSupport.assertEquals;
import static com.urntt.serverlist.gametest.TestSupport.assertTrue;

import com.mojang.blaze3d.platform.InputConstants;
import com.urntt.serverlist.ServerListClient;
import com.urntt.serverlist.automation.JoinAction;
import com.urntt.serverlist.automation.JoinTrigger;
import com.urntt.serverlist.automation.ReconnectOverride;
import com.urntt.serverlist.automation.ServerAutomation;
import com.urntt.serverlist.automation.ServerAutomationScreen;
import com.urntt.serverlist.automation.ServerSession;
import com.urntt.serverlist.automation.SlotClick;
import com.urntt.serverlist.compat.OneConfigBridge;
import com.urntt.serverlist.config.ConfigMode;
import com.urntt.serverlist.config.NumberRules;
import com.urntt.serverlist.config.ReconnectKeywordsScreen;
import com.urntt.serverlist.config.ReconnectRules;
import com.urntt.serverlist.config.ServerListConfig;
import com.urntt.serverlist.config.ServerListConfigScreen;
import com.urntt.serverlist.config.SettingKeys;
import com.urntt.serverlist.config.SettingValues;
import com.urntt.serverlist.multiplayer.ServerListScreenExt;
import com.urntt.serverlist.reconnect.ReconnectKeywords;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.ManageServerScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/**
 * The configuration file, the configuration modes and screen, what Disabled mode turns off in the server list, and
 * screenshots of every screen the mod changes in Chinese.
 *
 * <p>Runs first, so it sees the defaults of a fresh installation. The test client runs without OneConfig by default
 * and with it when Gradle is given {@code -PoneConfigRuntime=true}; the checks follow whichever modes are offered.
 */
@SuppressWarnings("UnstableApiUsage")
public final class ConfigGameTest implements FabricClientGameTest {
	/** The on/off settings below the mode button. */
	private static final int SETTING_TOGGLES = 9;

	/** Mouse wheel steps to the end of the mod's OneConfig page, or past it. */
	private static final int ONECONFIG_SCROLL_STEPS = 10;
	/** The number settings of the configuration screen, from top to bottom. */
	private static final int DELAY = 0;
	private static final int ATTEMPTS = 1;
	/** The label of the buttons that remove a row. */
	private static final String REMOVE_SYMBOL = "✕";

	@Override
	public void runTest(final ClientGameTestContext context) {
		ServerListConfig config = ServerListClient.config();
		assertTrue(Files.exists(ServerListConfig.defaultPath()), "the config file was not created");
		assertDefaults(config, "defaults");
		assertDefaults(ServerListConfig.load(ServerListConfig.defaultPath()), "defaults read back from the file");
		boolean oneConfigInstalled = FabricLoader.getInstance().isModLoaded(OneConfigBridge.MOD_ID);
		assertEquals(oneConfigInstalled, OneConfigBridge.isAvailable(), "OneConfig mode is available exactly when OneConfig is installed");
		// OneConfig mode is the default, and the custom settings apply while OneConfig is not installed.
		assertEquals(oneConfigInstalled ? ConfigMode.ONECONFIG : ConfigMode.CUSTOM, config.effectiveMode(), "default effective mode");

		testModeCycle(context, config, oneConfigInstalled);

		config.setShowPingMs(false);
		config.setSkipReverseDnsForIpAddresses(false);
		ServerListConfig reloaded = ServerListConfig.load(ServerListConfig.defaultPath());
		assertTrue(!reloaded.showPingMs() && !reloaded.skipReverseDnsForIpAddresses(), "changed settings were not saved");
		assertTrue(reloaded.dragToReorder() && reloaded.fasterServerPings(), "unchanged settings were not kept");
		testReconnectSettings(config);
		TestSupport.resetConfig();
		testNumberInputs(context, config);
		TestSupport.resetConfig();

		testKeywordEditor(context, config);
		testDisabledServerList(context, config);

		screenshotScreens(context, "en_us");
		TestSupport.setLanguage(context, "zh_cn");
		testEnglishKeywordInOtherLanguage(context);
		screenshotScreens(context, "zh_cn");
		TestSupport.setLanguage(context, "en_us");
		context.setScreen(TitleScreen::new);
	}

	private static void assertDefaults(final ServerListConfig config, final String what) {
		assertEquals(ConfigMode.ONECONFIG, config.storedMode(), "mode of the " + what);
		assertEquals(SettingValues.DEFAULTS, SettingValues.copyOf(config), what);
	}

	/**
	 * Clicks the mode button from the default mode through every offered mode and back. OneConfig mode is only
	 * offered while OneConfig is installed; otherwise the default OneConfig mode shows as custom.
	 */
	private static void testModeCycle(final ClientGameTestContext context, final ServerListConfig config, final boolean oneConfigInstalled) {
		List<ConfigMode> modes = oneConfigInstalled
				? List.of(ConfigMode.ONECONFIG, ConfigMode.DISABLED, ConfigMode.CUSTOM)
				: List.of(ConfigMode.CUSTOM, ConfigMode.DISABLED);
		// A custom value that differs from OneConfig's default shows which settings apply in OneConfig mode.
		config.setShowPingMs(false);

		openConfigScreen(context);
		assertEquals(!oneConfigInstalled, settingsActive(context), "settings editable in the default mode");
		TestSupport.hoverWidget(context, widget -> widget instanceof CycleButton<?> cycle && cycle.getValue() instanceof ConfigMode);
		context.takeScreenshot("config_default_mode");
		for (int i = 1; i <= modes.size(); i++) {
			ConfigMode expected = modes.get(i % modes.size());
			TestSupport.clickWidget(context, widget -> widget instanceof CycleButton<?> cycle && cycle.getValue() instanceof ConfigMode);
			context.waitForScreen(ServerListConfigScreen.class);
			context.waitTicks(2);
			assertEquals(expected, config.storedMode(), "mode after clicking the mode button");
			assertEquals(expected, ServerListConfig.load(ServerListConfig.defaultPath()).storedMode(), "saved mode");
			if (expected == ConfigMode.CUSTOM) {
				assertTrue(settingsActive(context), "the settings are not editable again in custom mode");
			} else {
				assertTrue(settingsInactive(context), "the settings are not greyed out in " + expected + " mode");
			}
			TestSupport.moveCursor(context, 0, 0);
			context.waitTick();
			context.takeScreenshot("config_" + expected.name().toLowerCase(Locale.ROOT));

			switch (expected) {
				case DISABLED -> {
					assertEquals(SettingValues.DISABLED, SettingValues.copyOf(ServerListClient.settings()), "settings in disabled mode");
					assertEquals(List.of(false), shownToggleValues(context).stream().distinct().toList(), "toggles shown in disabled mode");
				}
				case ONECONFIG -> testOneConfigMode(context);
				case CUSTOM -> assertTrue(!ServerListClient.settings().showPingMs(), "custom mode does not apply the custom settings");
			}
		}
		config.setShowPingMs(true);
		context.setScreen(TitleScreen::new);
	}

	/** In OneConfig mode, OneConfig's settings apply and the screen links to the mod's OneConfig page. */
	private static void testOneConfigMode(final ClientGameTestContext context) {
		assertTrue(ServerListClient.settings().showPingMs(), "OneConfig mode applies the custom settings instead of OneConfig's");
		assertEquals(SettingValues.DEFAULTS, SettingValues.copyOf(ServerListClient.settings()), "OneConfig's defaults");
		testOneConfigNumbers(context);

		Component openLabel = Component.translatable(SettingKeys.OPEN_ONECONFIG);
		TestSupport.clickWidget(context, widget -> widget instanceof Button && widget.getMessage().equals(openLabel));
		context.waitFor(client -> client.gui.screen() != null && !(client.gui.screen() instanceof ServerListConfigScreen));
		context.waitTicks(20);
		context.takeScreenshot("oneconfig_page");
		// The reconnecting settings are further down the page.
		double[] center = context.computeOnClient(client -> new double[] {client.gui.screen().width / 2.0, client.gui.screen().height / 2.0});
		TestSupport.moveCursor(context, center[0], center[1]);
		for (int i = 0; i < ONECONFIG_SCROLL_STEPS; i++) {
			context.getInput().scroll(-1);
			context.waitTicks(2);
		}
		context.waitTicks(20);
		context.takeScreenshot("oneconfig_page_reconnect");
		String shown = context.computeOnClient(client -> client.gui.screen().getClass().getName());
		LOGGER.info("Open in OneConfig shows {}", shown);
		openConfigScreen(context);
	}

	/** Numbers outside of the sliders' range also work when they come from OneConfig. */
	private static void testOneConfigNumbers(final ClientGameTestContext context) {
		setInOneConfig(context, "reconnectDelaySeconds", 0.1F);
		setInOneConfig(context, "reconnectMaxAttempts", -1.0F);
		assertEquals(0.1, ServerListClient.settings().reconnectDelaySeconds(), "delay from OneConfig");
		assertEquals(-1, ServerListClient.settings().reconnectMaxAttempts(), "attempts from OneConfig");
		openConfigScreen(context);
		assertEquals("Delay: 0.1 s", context.computeOnClient(client -> TestSupport.slider(client, DELAY).getMessage().getString()), "delay shown in OneConfig mode");
		assertEquals("Attempts: Unlimited", context.computeOnClient(client -> TestSupport.slider(client, ATTEMPTS).getMessage().getString()),
				"attempts shown in OneConfig mode");
		assertTrue(context.computeOnClient(client -> TestSupport.numberInputs(client).stream()
				.allMatch(input -> input.children().stream().noneMatch(widget -> widget.active))), "the numbers are not greyed out in OneConfig mode");
		setInOneConfig(context, "reconnectDelaySeconds", (float) SettingValues.DEFAULTS.reconnectDelaySeconds());
		setInOneConfig(context, "reconnectMaxAttempts", (float) SettingValues.DEFAULTS.reconnectMaxAttempts());
		openConfigScreen(context);
	}

	/** Sets an option of the mod's OneConfig page. The tests are compiled without OneConfig. */
	private static void setInOneConfig(final ClientGameTestContext context, final String option, final Object value) {
		context.runOnClient(client -> {
			try {
				Object tree = invoke(OneConfigBridge.settings().orElseThrow(), "getTree");
				Object property = tree.getClass().getMethod("getProp", String.class).invoke(tree, option);
				property.getClass().getMethod("setAs", Object.class).invoke(property, value);
			} catch (ReflectiveOperationException e) {
				throw new AssertionError("Could not set " + option + " in OneConfig", e);
			}
		});
	}

	private static Object invoke(final Object target, final String method) throws ReflectiveOperationException {
		return target.getClass().getMethod(method).invoke(target);
	}

	/** Unusual numbers are saved as they are, and useless keywords never reach the settings or the file. */
	private static void testReconnectSettings(final ServerListConfig config) {
		config.setAutoReconnect(true);
		config.setReconnectDelaySeconds(0.25);
		config.setReconnectMaxAttempts(-1);
		config.setReconnectKeywords(List.of(" first ", "", "second", "first"));
		for (ServerListConfig saved : List.of(config, ServerListConfig.load(ServerListConfig.defaultPath()))) {
			assertTrue(saved.autoReconnect(), "automatic reconnecting was not saved");
			assertEquals(0.25, saved.reconnectDelaySeconds(), "delay below the slider's range");
			assertEquals(-1, saved.reconnectMaxAttempts(), "unlimited attempts");
			assertEquals(List.of("first", "second"), saved.reconnectKeywords(), "keywords with spaces, blanks and duplicates");
		}

		// Whole numbers, as versions before 1.3.0 wrote them, and a delay that only an edited file can hold.
		ServerListConfig older = loadText("{\"reconnectDelaySeconds\": 30, \"reconnectMaxAttempts\": 7}");
		assertEquals(30.0, older.reconnectDelaySeconds(), "delay saved by an older version");
		assertEquals(7, older.reconnectMaxAttempts(), "attempts saved by an older version");
		assertEquals(ReconnectRules.DEFAULT_DELAY_SECONDS, loadText("{\"reconnectDelaySeconds\": -3}").reconnectDelaySeconds(), "negative delay in the file");
	}

	/** Loads a configuration file with this text. */
	private static ServerListConfig loadText(final String json) {
		try {
			Path file = Files.createTempFile("serverlist-gametest", ".json");
			try {
				Files.writeString(file, json);
				return ServerListConfig.load(file);
			} finally {
				Files.delete(file);
			}
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	/**
	 * Typed numbers are saved even outside of the slider's range. Invalid text leaves the number from before typing, not
	 * what was left in the box on the way there.
	 */
	private static void testNumberInputs(final ClientGameTestContext context, final ServerListConfig config) {
		openConfigScreen(context);
		assertTyped(context, config, DELAY, "0.25", "Delay: 0.25 s", 0.25);
		assertTyped(context, config, DELAY, "0", "Delay: 0 s", 0);
		assertTyped(context, config, DELAY, "1000000", "Delay: 1000000 s", 1_000_000);
		TestSupport.screenshot(context, "config_number_above_slider");
		for (String invalid : List.of("-1", "", "ten", "1e3", "NaN", ".")) {
			assertTyped(context, config, DELAY, invalid, "Delay: 1000000 s", 1_000_000);
		}
		TestSupport.screenshot(context, "config_number_invalid");
		assertTyped(context, config, DELAY, "12.5", "Delay: 12.5 s", 12.5);

		assertTyped(context, config, ATTEMPTS, "0", "Attempts: 0", 0);
		assertTyped(context, config, ATTEMPTS, "-1", "Attempts: Unlimited", -1);
		assertTyped(context, config, ATTEMPTS, "2147483647", "Attempts: 2147483647", Integer.MAX_VALUE);
		for (String invalid : List.of("2147483648", "1.5", "")) {
			assertTyped(context, config, ATTEMPTS, invalid, "Attempts: 2147483647", Integer.MAX_VALUE);
		}

		// The slider keeps to whole numbers in its range, from a click in the middle, a drag past its end, and the arrow keys.
		AbstractSliderButton delay = context.computeOnClient(client -> TestSupport.slider(client, DELAY));
		TestSupport.clickWidget(context, widget -> widget == delay);
		double middle = config.reconnectDelaySeconds();
		assertTrue(middle == Math.rint(middle) && Math.abs(middle - 152) < 3, "the middle of the slider set a delay of " + middle);
		assertEquals(NumberRules.format(middle), boxText(context, DELAY), "text after clicking the slider");
		double[] center = TestSupport.widgetCenter(context, widget -> widget == delay);
		TestSupport.moveCursor(context, center[0], center[1]);
		context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTick();
		TestSupport.moveCursor(context, center[0] + delay.getWidth(), center[1]);
		context.waitTicks(2);
		context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTick();
		assertEquals((double) ReconnectRules.DELAY_SECONDS.sliderMax(), config.reconnectDelaySeconds(), "delay at the end of the slider");
		context.getInput().pressKey(InputConstants.KEY_LEFT);
		context.waitTick();
		assertEquals(ReconnectRules.DELAY_SECONDS.sliderMax() - 1.0, config.reconnectDelaySeconds(), "delay after the left arrow key");
		context.setScreen(TitleScreen::new);
	}

	private static void assertTyped(
			final ClientGameTestContext context, final ServerListConfig config, final int input, final String text, final String label, final double saved) {
		assertEquals(label, TestSupport.typeNumber(context, input, text), "slider label for '" + text + "'");
		for (ServerListConfig read : List.of(config, ServerListConfig.load(ServerListConfig.defaultPath()))) {
			assertEquals(saved, input == DELAY ? read.reconnectDelaySeconds() : read.reconnectMaxAttempts(), "saved number for '" + text + "'");
		}
	}

	private static String boxText(final ClientGameTestContext context, final int input) {
		return context.computeOnClient(client -> ((EditBox) TestSupport.numberInputs(client).get(input).children().getLast()).getValue());
	}

	/** Done saves the edited keywords, Cancel does not, and the defaults can be restored. */
	private static void testKeywordEditor(final ClientGameTestContext context, final ServerListConfig config) {
		Component open = Component.translatable(SettingKeys.RECONNECT_KEYWORDS);
		openConfigScreen(context);
		TestSupport.clickButton(context, open);
		context.waitForScreen(ReconnectKeywordsScreen.class);

		TestSupport.clickButton(context, Component.literal(REMOVE_SYMBOL));
		TestSupport.clickButton(context, Component.translatable(SettingKeys.RECONNECT_KEYWORDS + ".add"));
		context.runOnClient(client -> TestSupport.widgets(client).stream()
				.filter(EditBox.class::isInstance).map(EditBox.class::cast).toList().getLast().setValue("maintenance"));
		TestSupport.clickButton(context, CommonComponents.GUI_CANCEL);
		context.waitForScreen(ServerListConfigScreen.class);
		assertEquals(ReconnectRules.DEFAULT_KEYWORDS, config.reconnectKeywords(), "keywords after Cancel");

		TestSupport.clickButton(context, open);
		context.waitForScreen(ReconnectKeywordsScreen.class);
		TestSupport.clickButton(context, Component.literal(REMOVE_SYMBOL));
		TestSupport.clickButton(context, Component.translatable(SettingKeys.RECONNECT_KEYWORDS + ".add"));
		context.waitTick();
		TestSupport.clickWidget(context, widget -> widget instanceof EditBox field && field.getValue().isEmpty());
		context.getInput().typeChars("maintenance");
		context.waitTick();
		TestSupport.clickButton(context, CommonComponents.GUI_DONE);
		context.waitForScreen(ServerListConfigScreen.class);
		List<String> expected = new ArrayList<>(ReconnectRules.DEFAULT_KEYWORDS);
		expected.removeFirst();
		expected.add("maintenance");
		assertEquals(expected, ServerListConfig.load(ServerListConfig.defaultPath()).reconnectKeywords(), "saved keywords after Done");

		TestSupport.clickButton(context, open);
		context.waitForScreen(ReconnectKeywordsScreen.class);
		TestSupport.clickButton(context, Component.translatable(SettingKeys.RECONNECT_KEYWORDS + ".reset"));
		TestSupport.clickButton(context, CommonComponents.GUI_DONE);
		context.waitForScreen(ServerListConfigScreen.class);
		assertEquals(ReconnectRules.DEFAULT_KEYWORDS, config.reconnectKeywords(), "keywords after Reset to Defaults");
		context.setScreen(TitleScreen::new);
	}

	/** Vanilla's messages match English keywords although the player sees them in another language. */
	private static void testEnglishKeywordInOtherLanguage(final ClientGameTestContext context) {
		context.runOnClient(client -> {
			Component timeout = Component.translatable("disconnect.timeout");
			LOGGER.info("Vanilla's timeout message in Chinese: {}", timeout.getString());
			assertTrue(!timeout.getString().toLowerCase(Locale.ROOT).contains("timed out"), "vanilla's timeout message is not translated");
			assertTrue(ReconnectKeywords.matches(timeout, List.of("timed out")), "the English keyword does not match vanilla's Chinese timeout message");
			assertTrue(ReconnectKeywords.matches(timeout, List.of(timeout.getString())), "the shown Chinese text does not match");
		});
	}

	/**
	 * In disabled mode the server list works like vanilla: no search box, right-click does not edit, and dragging
	 * does not reorder.
	 */
	private static void testDisabledServerList(final ClientGameTestContext context, final ServerListConfig config) {
		config.setMode(ConfigMode.DISABLED);
		int[] originalWindow = TestSupport.useRoomyWindow(context);
		TestSupport.saveServers(context, TestSupport.NAMES);
		JoinMultiplayerScreen screen = TestSupport.openServerList(context);
		assertTrue(context.computeOnClient(client -> ((ServerListScreenExt) screen).serverlist$searchBox()) == null,
				"the server list has a search box in disabled mode");

		TestSupport.click(context, TestSupport.textPoint(context, screen, "Charlie"), InputConstants.MOUSE_BUTTON_RIGHT);
		context.waitTicks(2);
		assertTrue(!(TestSupport.currentScreen(context) instanceof ManageServerScreen), "right-click edits a server in disabled mode");

		TestSupport.dragServer(context, screen, "Alpha", "Delta");
		assertEquals(TestSupport.NAMES, TestSupport.savedNames(context), "saved order after dragging in disabled mode");

		config.setMode(ConfigMode.CUSTOM);
		TestSupport.restoreWindow(context, originalWindow);
		context.setScreen(TitleScreen::new);
	}

	private static void screenshotScreens(final ClientGameTestContext context, final String language) {
		openConfigScreen(context);
		TestSupport.moveCursor(context, 0, 0);
		context.waitTick();
		context.takeScreenshot("config_" + language);

		TestSupport.saveServers(context, List.of("Alpha", "Bravo"));
		TestSupport.openServerList(context);
		TestSupport.moveCursor(context, 0, 0);
		context.waitTick();
		context.takeScreenshot("server_list_" + language);

		TestServerInfoExtension.enabled = true;
		ForeignWidget.enabled = true;
		context.setScreen(() -> new ManageServerScreen(new TitleScreen(), Component.translatable("manageServer.add.title"),
				result -> { }, new ServerData("", "", ServerData.Type.OTHER)));
		context.waitTick();
		TestSupport.moveCursor(context, 0, 0);
		context.waitTick();
		context.takeScreenshot("server_info_" + language);
		TestServerInfoExtension.enabled = false;
		ForeignWidget.enabled = false;

		openConfigScreen(context);
		TestSupport.hoverWidget(context, widget -> widget.getMessage().equals(Component.translatable(SettingKeys.RECONNECT_KEYWORDS)));
		context.takeScreenshot("config_reconnect_" + language);
		TestSupport.clickButton(context, Component.translatable(SettingKeys.RECONNECT_KEYWORDS));
		context.waitForScreen(ReconnectKeywordsScreen.class);
		TestSupport.screenshot(context, "reconnect_keywords_" + language);

		ServerData server = new ServerData("Local", "127.0.0.1", ServerData.Type.OTHER);
		new ServerAutomation(ReconnectOverride.ON, JoinTrigger.AFTER_RECONNECT, List.of(
				new JoinAction(JoinAction.Type.SEND_TEXT, "/server survival", 2),
				new JoinAction(JoinAction.Type.USE_HOTBAR_ITEM, "1", 0.5),
				new JoinAction(JoinAction.Type.CLICK_MENU_SLOT, "14", 0, 0, SlotClick.SHIFT_RIGHT),
				new JoinAction(JoinAction.Type.PRESS_INPUT, "key.keyboard.left.control+key.mouse.right", 1.5, -1, SlotClick.LEFT),
				new JoinAction(JoinAction.Type.PRESS_INPUT, "", 0))).applyTo(server);
		context.setScreen(() -> new ServerAutomationScreen(new TitleScreen(), server));
		context.waitTicks(2);
		TestSupport.screenshot(context, "server_automation_" + language);
		TestSupport.hoverWidget(context, widget -> widget.getMessage().getString().equals(ServerAutomationScreen.ADD.getString()));
		TestSupport.screenshot(context, "server_automation_end_" + language);

		context.runOnClient(client -> ServerSession.start(server));
		context.setScreen(() -> new DisconnectedScreen(new TitleScreen(), Component.translatable("disconnect.lost"), Component.translatable("disconnect.timeout")));
		context.waitTick();
		TestSupport.screenshot(context, "disconnected_" + language);
		context.setScreen(TitleScreen::new);
	}

	private static void openConfigScreen(final ClientGameTestContext context) {
		context.setScreen(() -> new ServerListConfigScreen(new TitleScreen()));
		// The option list positions its widgets while rendering, so let it render before clicking.
		context.waitTicks(2);
	}

	private static boolean settingsActive(final ClientGameTestContext context) {
		return context.computeOnClient(client -> settingToggles(client).stream().allMatch(toggle -> toggle.active));
	}

	private static boolean settingsInactive(final ClientGameTestContext context) {
		return context.computeOnClient(client -> settingToggles(client).stream().noneMatch(toggle -> toggle.active));
	}

	private static List<Boolean> shownToggleValues(final ClientGameTestContext context) {
		return context.computeOnClient(client -> settingToggles(client).stream()
				.map(toggle -> (Boolean) toggle.getValue())
				.toList());
	}

	/** The on/off buttons of the settings, without the mode button. */
	private static List<CycleButton<?>> settingToggles(final Minecraft client) {
		List<CycleButton<?>> toggles = TestSupport.widgets(client).stream()
				.filter(widget -> widget instanceof CycleButton<?> cycle && cycle.getValue() instanceof Boolean)
				.<CycleButton<?>>map(widget -> (CycleButton<?>) widget)
				.toList();
		assertEquals(SETTING_TOGGLES, toggles.size(), "on/off settings on the configuration screen");
		return toggles;
	}
}
