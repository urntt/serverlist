package com.urntt.serverlist.gametest;

import static com.urntt.serverlist.gametest.TestSupport.LOGGER;
import static com.urntt.serverlist.gametest.TestSupport.assertEquals;
import static com.urntt.serverlist.gametest.TestSupport.assertTrue;
import static com.urntt.serverlist.gametest.TestSupport.clickButton;
import static com.urntt.serverlist.gametest.TestSupport.clickWidget;
import static com.urntt.serverlist.gametest.TestSupport.kick;

import com.mojang.blaze3d.platform.InputConstants;
import com.urntt.serverlist.ServerListClient;
import com.urntt.serverlist.automation.AutomationServerInfoExtension;
import com.urntt.serverlist.automation.JoinAction;
import com.urntt.serverlist.automation.JoinActionRunner;
import com.urntt.serverlist.automation.JoinTrigger;
import com.urntt.serverlist.automation.ReconnectOverride;
import com.urntt.serverlist.automation.ServerAutomation;
import com.urntt.serverlist.automation.ServerAutomationScreen;
import com.urntt.serverlist.gametest.mixin.ChatComponentAccessor;
import com.urntt.serverlist.mixin.ManageServerScreenAccessor;
import com.urntt.serverlist.reconnect.DisconnectedScreenExt;
import com.urntt.serverlist.reconnect.ReconnectControls;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ManageServerScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.commands.Commands;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerConfigurationPacketListenerImpl;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The per-server settings and the join actions: editing and saving them, and what the server receives from the actions.
 */
@SuppressWarnings("UnstableApiUsage")
public final class JoinActionsGameTest implements FabricClientGameTest {
	/** A command of the test server that opens a menu with an item in {@link #MENU_SLOT}. */
	private static final String MENU_COMMAND = "serverlist-menu";
	private static final int MENU_SLOT = 14;
	private static final int HOTBAR_SLOT = 3;
	private static final String CHAT = "Hello from the join actions";
	/** Longer than any delay of the test's actions. */
	private static final int NOTHING_HAPPENS_TICKS = 40;

	/** What the test server received, in order. */
	private static final List<String> RECEIVED = new CopyOnWriteArrayList<>();
	private static final AtomicInteger JOINS = new AtomicInteger();

	@Override
	public void runTest(final ClientGameTestContext context) {
		TestSupport.resetConfig();
		registerServerSide();
		ClientPlayConnectionEvents.JOIN.register((listener, sender, client) -> JOINS.incrementAndGet());

		testStorage(context);
		try (TestDedicatedServerContext server = TestSupport.createServer(context)) {
			ServerData data = TestSupport.serverData(server);
			int[] originalWindow = TestSupport.useRoomyWindow(context);
			testEditing(context, data);
			TestSupport.restoreWindow(context, originalWindow);
			testActions(context, server, data);
			testTrigger(context, server, data);
			testTimeout(context, server, data);
			testSetting(context, server, data);
			testEditingWhilePlaying(context, server, data);
		}
		TestSupport.resetConfig();
		context.setScreen(TitleScreen::new);
	}

	private static void registerServerSide() {
		CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) ->
				dispatcher.register(Commands.literal(MENU_COMMAND).executes(command -> {
					RECEIVED.add("command");
					openMenu(command.getSource().getPlayerOrException());
					return 1;
				})));
		ServerMessageEvents.CHAT_MESSAGE.register((message, sender, bound) -> RECEIVED.add("chat " + message.signedContent()));
		UseItemCallback.EVENT.register((player, level, hand) -> {
			if (!level.isClientSide()) {
				RECEIVED.add("use " + (player.getInventory().getSelectedSlot() + 1));
			}
			return InteractionResult.PASS;
		});
	}

	/** Opens a menu like a lobby's server selector, which closes when the player clicks in it. */
	private static void openMenu(final ServerPlayer target) {
		SimpleContainer container = new SimpleContainer(27);
		container.setItem(MENU_SLOT - 1, new ItemStack(Items.COMPASS));
		target.openMenu(new SimpleMenuProvider((id, inventory, player) -> new SelectorMenu(id, inventory, container), Component.literal("Servers")));
	}

	private static final class SelectorMenu extends ChestMenu {
		private SelectorMenu(final int id, final Inventory inventory, final SimpleContainer container) {
			super(MenuType.GENERIC_9x3, id, inventory, container, 3);
		}

		@Override
		public void clicked(final int slotIndex, final int buttonNum, final ContainerInput containerInput, final Player player) {
			RECEIVED.add("click " + (slotIndex + 1) + " " + containerInput + " " + buttonNum);
			((ServerPlayer) player).closeContainer();
		}
	}

	/** The settings survive saving, loading and both of vanilla's ways to copy a server; damaged ones are ignored. */
	private static void testStorage(final ClientGameTestContext context) {
		ServerAutomation automation = new ServerAutomation(ReconnectOverride.ON, JoinTrigger.AFTER_RECONNECT, List.of(
				new JoinAction(JoinAction.Type.SEND_TEXT, " /login secret ", 3),
				new JoinAction(JoinAction.Type.USE_HOTBAR_ITEM, "9", 0),
				new JoinAction(JoinAction.Type.CLICK_MENU_SLOT, "54", 1234.05)));
		assertEquals("/login secret", automation.actions().getFirst().value(), "text of an action without the spaces around it");
		assertTrue(!automation.toString().contains("secret"), "the text of an action can reach the log");

		context.runOnClient(client -> {
			ServerData data = new ServerData("Stored", "127.0.0.1", ServerData.Type.OTHER);
			CompoundTag vanilla = data.write();
			automation.applyTo(data);
			CompoundTag tag = data.write();
			assertEquals(automation, ServerAutomation.of(ServerData.read(tag)), "settings read back");
			assertEquals(ServerAutomation.DEFAULT, ServerAutomation.of(ServerData.read(vanilla)), "settings of a server saved by vanilla");
			assertTrue(!vanilla.contains(ServerListClient.MOD_ID), "the defaults are written to servers.dat");

			ServerData copy = new ServerData("", "", ServerData.Type.OTHER);
			copy.copyFrom(data);
			assertEquals(automation, ServerAutomation.of(copy), "settings after copyFrom");
			ServerData entry = new ServerData("", "", ServerData.Type.OTHER);
			entry.copyNameIconFrom(data);
			assertEquals(automation, ServerAutomation.of(entry), "settings after copyNameIconFrom");

			// Versions before 1.3.0 stored whole numbers.
			CompoundTag stored = tag.getCompoundOrEmpty(ServerListClient.MOD_ID);
			CompoundTag firstAction = stored.getListOrEmpty("actions").getCompoundOrEmpty(0);
			firstAction.putInt("delay", 7);
			assertEquals(7.0, ServerAutomation.of(ServerData.read(tag)).actions().getFirst().delaySeconds(), "delay saved by an older version");
			firstAction.putDouble("delay", -1);
			assertEquals(ServerAutomation.DEFAULT, ServerAutomation.of(ServerData.read(tag)), "settings with a negative delay");
			firstAction.putInt("delay", 0);

			stored.putString("trigger", "sometimes");
			ServerData damaged = ServerData.read(tag);
			assertEquals(ServerAutomation.DEFAULT, ServerAutomation.of(damaged), "damaged settings");
			assertEquals("Stored", damaged.name, "name of a server with damaged settings");
		});
	}

	/** Edits a server's settings like a player, from the server list, and checks what is saved. */
	private static void testEditing(final ClientGameTestContext context, final ServerData data) {
		TestSupport.saveServerData(context, List.of(new ServerData("Other", "127.0.0.1:1", ServerData.Type.OTHER), data));
		JoinMultiplayerScreen list = TestSupport.openServerList(context);
		openAutomation(context, list, data.name);

		clickButton(context, Component.translatable("options.generic_value",
				Component.translatable("serverlist.automation.reconnect"),
				Component.translatable("serverlist.automation.reconnect.follow", Component.translatable("options.off"))));
		clickButton(context, ServerAutomationScreen.ADD);
		assertTrue(!doneActive(context), "an action without text can be saved");
		typeInto(context, 0, "/" + MENU_COMMAND);
		assertTrue(doneActive(context), "a complete action cannot be saved");

		clickButton(context, ServerAutomationScreen.ADD);
		setType(context, 1, JoinAction.Type.CLICK_MENU_SLOT);
		typeInto(context, 1, "55");
		assertTrue(!doneActive(context), "a slot outside of every menu can be saved");
		clickWidget(context, widget -> widget instanceof EditBox field && field.getValue().equals("55"));
		context.getInput().pressKey(InputConstants.getKey("key.keyboard.backspace"));
		context.waitTick();
		assertTrue(doneActive(context), "slot 5 cannot be saved");
		TestSupport.screenshot(context, "server_automation_editing");
		context.clickScreenButton("gui.done");
		context.waitForScreen(ManageServerScreen.class);

		// Only the server screen's own Done saves.
		assertEquals(ServerAutomation.DEFAULT, saved(context, data.name), "settings saved before pressing Done on the server screen");
		context.clickScreenButton("gui.cancel");
		context.waitForScreen(JoinMultiplayerScreen.class);
		assertEquals(ServerAutomation.DEFAULT, saved(context, data.name), "settings after cancelling the server screen");

		openAutomation(context, list, data.name);
		clickButton(context, ServerAutomationScreen.ADD);
		typeInto(context, 0, CHAT);
		clickButton(context, ServerAutomationScreen.ADD);
		setType(context, 1, JoinAction.Type.USE_HOTBAR_ITEM);
		typeInto(context, 1, "2");
		assertEquals("Wait: 0.5 s", TestSupport.typeNumber(context, 0, "0.5"), "label for a delay with decimals");
		TestSupport.typeNumber(context, 1, "-1");
		assertTrue(!doneActive(context), "a negative delay can be saved");
		TestSupport.screenshot(context, "server_automation_invalid_delay");
		assertEquals("Wait: 90 s", TestSupport.typeNumber(context, 1, "90"), "label for a delay above the slider's range");
		assertTrue(doneActive(context), "a delay above the slider's range cannot be saved");
		// Move the first action down, which puts the slot first.
		clickWidget(context, widget -> widget.getMessage().getString().equals("▼"));
		context.waitTick();
		context.clickScreenButton("gui.done");
		context.waitForScreen(ManageServerScreen.class);
		context.runOnClient(client -> ((ManageServerScreenAccessor) client.gui.screen()).serverlist$nameEdit().setValue("Renamed"));
		context.clickScreenButton("gui.done");
		context.waitForScreen(JoinMultiplayerScreen.class);
		ServerAutomation expected = new ServerAutomation(ReconnectOverride.FOLLOW, JoinTrigger.EVERY_JOIN, List.of(
				new JoinAction(JoinAction.Type.USE_HOTBAR_ITEM, "2", 90),
				new JoinAction(JoinAction.Type.SEND_TEXT, CHAT, 0.5)));
		assertEquals(expected, saved(context, "Renamed"), "settings after saving and renaming the server");

		TestSupport.dragServer(context, list, "Renamed", "Other");
		assertEquals(List.of("Renamed", "Other"), TestSupport.savedNames(context), "saved order after dragging");
		assertEquals(expected, saved(context, "Renamed"), "settings after dragging the server");
		assertEquals(ServerAutomation.DEFAULT, saved(context, "Other"), "settings of the other server");
	}

	/**
	 * A lobby: a command opens a menu, a click in it moves the player to another server, and an item and a chat message
	 * follow there. The second join within the same connection does not start the actions again.
	 */
	private static void testActions(final ClientGameTestContext context, final TestDedicatedServerContext server, final ServerData data) {
		new ServerAutomation(ReconnectOverride.FOLLOW, JoinTrigger.EVERY_JOIN, List.of(
				new JoinAction(JoinAction.Type.SEND_TEXT, "/" + MENU_COMMAND, 0),
				new JoinAction(JoinAction.Type.CLICK_MENU_SLOT, Integer.toString(MENU_SLOT), 1),
				new JoinAction(JoinAction.Type.USE_HOTBAR_ITEM, Integer.toString(HOTBAR_SLOT), 0),
				new JoinAction(JoinAction.Type.SEND_TEXT, CHAT, 1))).applyTo(data);
		RECEIVED.clear();
		JOINS.set(0);
		TestSupport.connect(context, data);
		context.waitFor(client -> RECEIVED.size() >= 2, 600);
		List<String> expected = new ArrayList<>(List.of("command", "click " + MENU_SLOT + " PICKUP 0"));
		assertEquals(expected, List.copyOf(RECEIVED), "received before the player was moved");

		// What the client sees when a proxy moves the player: back to the configuration phase, then a new world.
		server.runOnServer(minecraftServer -> player(minecraftServer).connection.switchToConfig());
		server.waitFor(minecraftServer -> configuring(minecraftServer) != null);
		server.runOnServer(minecraftServer -> configuring(minecraftServer).returnToWorld());
		context.waitFor(client -> JOINS.get() == 2);
		TestSupport.waitForWorld(context);
		context.waitTicks(NOTHING_HAPPENS_TICKS);
		assertEquals(expected, List.copyOf(RECEIVED), "received while the hotbar slot is empty");

		server.runOnServer(minecraftServer -> player(minecraftServer).getInventory().setItem(HOTBAR_SLOT - 1, new ItemStack(Items.COMPASS)));
		context.waitFor(client -> RECEIVED.size() >= 4);
		expected.add("use " + HOTBAR_SLOT);
		expected.add("chat " + CHAT);
		context.waitTicks(NOTHING_HAPPENS_TICKS);
		LOGGER.info("Join actions received by the server over {} joins: {}", JOINS.get(), RECEIVED);
		assertEquals(expected, List.copyOf(RECEIVED), "received by the server");
	}

	private static ServerConfigurationPacketListenerImpl configuring(final MinecraftServer server) {
		return server.getConnection().getConnections().stream()
				.map(connection -> connection.getPacketListener())
				.filter(ServerConfigurationPacketListenerImpl.class::isInstance)
				.map(ServerConfigurationPacketListenerImpl.class::cast)
				.findFirst()
				.orElse(null);
	}

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	/** Actions meant for automatic reconnects do not run when the player joins. */
	private static void testTrigger(final ClientGameTestContext context, final TestDedicatedServerContext server, final ServerData data) {
		kick(context, server, "Kicked");
		new ServerAutomation(ReconnectOverride.ON, JoinTrigger.AFTER_RECONNECT, List.of(
				new JoinAction(JoinAction.Type.SEND_TEXT, CHAT, 0))).applyTo(data);
		RECEIVED.clear();
		TestSupport.join(context, data);
		context.waitTicks(NOTHING_HAPPENS_TICKS);
		assertEquals(List.of(), List.copyOf(RECEIVED), "received after joining by hand");

		kick(context, server, "Server restarting");
		TestSupport.waitForWorld(context);
		context.waitTicks(NOTHING_HAPPENS_TICKS);
		assertEquals(List.of("chat " + CHAT), List.copyOf(RECEIVED), "received after an automatic reconnect");
	}

	/** If no menu opens, the remaining actions are skipped and the player is told, without the text of the actions. */
	private static void testTimeout(final ClientGameTestContext context, final TestDedicatedServerContext server, final ServerData data) {
		kick(context, server, "Kicked");
		new ServerAutomation(ReconnectOverride.FOLLOW, JoinTrigger.EVERY_JOIN, List.of(
				new JoinAction(JoinAction.Type.CLICK_MENU_SLOT, "1", 0),
				new JoinAction(JoinAction.Type.SEND_TEXT, CHAT, 0))).applyTo(data);
		RECEIVED.clear();
		TestSupport.join(context, data);
		String expected = Component.translatable("serverlist.automation.timedOut", 1, JoinAction.Type.CLICK_MENU_SLOT.label(), 10).getString();
		int ticks = context.waitFor(client -> chatMessages(client.gui.hud.getChat()).contains(expected), JoinActionRunner.WAIT_LIMIT_TICKS + 40);
		LOGGER.info("The join actions gave up after {} ticks", ticks);
		assertTrue(ticks >= JoinActionRunner.WAIT_LIMIT_TICKS - 20, "gave up too early");
		context.waitTicks(NOTHING_HAPPENS_TICKS);
		assertEquals(List.of(), List.copyOf(RECEIVED), "received after giving up");
		context.takeScreenshot("join_actions_timed_out");
	}

	private static List<String> chatMessages(final Object chat) {
		return ((ChatComponentAccessor) chat).serverlistGametest$allMessages().stream().map(message -> message.content().getString()).toList();
	}

	private static void testSetting(final ClientGameTestContext context, final TestDedicatedServerContext server, final ServerData data) {
		kick(context, server, "Kicked");
		new ServerAutomation(ReconnectOverride.FOLLOW, JoinTrigger.EVERY_JOIN, List.of(
				new JoinAction(JoinAction.Type.SEND_TEXT, CHAT, 0))).applyTo(data);
		RECEIVED.clear();
		ServerListClient.config().setJoinActions(false);
		TestSupport.join(context, data);
		context.waitTicks(NOTHING_HAPPENS_TICKS);
		assertEquals(List.of(), List.copyOf(RECEIVED), "received although join actions are turned off");
		ServerListClient.config().setJoinActions(true);
	}

	/** Settings changed in the server list opened in game apply to the current connection. */
	private static void testEditingWhilePlaying(final ClientGameTestContext context, final TestDedicatedServerContext server, final ServerData data) {
		kick(context, server, "Kicked");
		ServerAutomation.DEFAULT.applyTo(data);
		TestSupport.saveServerData(context, List.of(data));
		TestSupport.join(context, data);
		context.setScreen(() -> new JoinMultiplayerScreen(new PauseScreen(true)));
		context.waitTicks(2);
		JoinMultiplayerScreen list = (JoinMultiplayerScreen) TestSupport.currentScreen(context);
		openAutomation(context, list, data.name);
		clickWidget(context, widget -> widget instanceof CycleButton<?> cycle && cycle.getValue() == ReconnectOverride.FOLLOW);
		context.clickScreenButton("gui.done");
		context.waitForScreen(ManageServerScreen.class);
		context.clickScreenButton("gui.done");
		context.waitForScreen(JoinMultiplayerScreen.class);
		assertEquals(ReconnectOverride.ON, saved(context, data.name).reconnect(), "saved choice");

		kick(context, server, "Server restarting");
		assertTrue(context.computeOnClient(client -> ((DisconnectedScreenExt) client.gui.screen()).serverlist$reconnectControls()) != null
				&& TestSupport.hasWidget(context, ReconnectControls.STOP), "the choice made while playing does not apply to the current connection");
	}

	/** Selects the server, presses Edit, and opens the per-server settings from there. */
	private static void openAutomation(final ClientGameTestContext context, final JoinMultiplayerScreen list, final String name) {
		TestSupport.click(context, TestSupport.textPoint(context, list, name), InputConstants.MOUSE_BUTTON_LEFT);
		context.clickScreenButton("selectServer.edit");
		context.waitForScreen(ManageServerScreen.class);
		context.waitTick();
		clickButton(context, AutomationServerInfoExtension.OPEN);
		context.waitForScreen(ServerAutomationScreen.class);
		context.waitTicks(2);
	}

	/** Types into the text field of the action with this index. */
	private static void typeInto(final ClientGameTestContext context, final int index, final String text) {
		EditBox field = context.computeOnClient(client -> TestSupport.widgets(client).stream()
				// The text boxes of the numbers are of a class of their own.
				.filter(widget -> widget.getClass() == EditBox.class).map(EditBox.class::cast).toList().get(index));
		clickWidget(context, widget -> widget == field);
		context.getInput().typeChars(text);
		context.waitTick();
	}

	/** Clicks the type button of the action with this index until it shows {@code type}. */
	private static void setType(final ClientGameTestContext context, final int index, final JoinAction.Type type) {
		for (int i = 0; i < JoinAction.Type.values().length; i++) {
			CycleButton<?> button = context.computeOnClient(client -> TestSupport.widgets(client).stream()
					.filter(widget -> widget instanceof CycleButton<?> cycle && cycle.getValue() instanceof JoinAction.Type)
					.<CycleButton<?>>map(widget -> (CycleButton<?>) widget).toList().get(index));
			if (button.getValue() == type) {
				return;
			}
			clickWidget(context, widget -> widget == button);
			context.waitTick();
		}
		throw new AssertionError("the type button does not offer " + type);
	}

	private static boolean doneActive(final ClientGameTestContext context) {
		return context.computeOnClient(client -> TestSupport.widget(client, Component.translatable("gui.done")).active);
	}

	/** The settings of the named server, read back from disk. */
	private static ServerAutomation saved(final ClientGameTestContext context, final String name) {
		return context.computeOnClient(client -> {
			ServerList list = new ServerList(client);
			list.load();
			for (int i = 0; i < list.size(); i++) {
				if (list.get(i).name.equals(name)) {
					return ServerAutomation.of(list.get(i));
				}
			}
			throw new AssertionError("no saved server " + name);
		});
	}
}
