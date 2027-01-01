package com.urntt.serverlist.gametest;

import static com.urntt.serverlist.gametest.TestSupport.LOGGER;
import static com.urntt.serverlist.gametest.TestSupport.assertEquals;
import static com.urntt.serverlist.gametest.TestSupport.assertTrue;
import static com.urntt.serverlist.gametest.TestSupport.clickWidget;
import static com.urntt.serverlist.gametest.TestSupport.kick;

import com.mojang.blaze3d.platform.InputConstants;
import com.urntt.serverlist.ServerListClient;
import com.urntt.serverlist.automation.JoinAction;
import com.urntt.serverlist.automation.JoinTrigger;
import com.urntt.serverlist.automation.ReconnectOverride;
import com.urntt.serverlist.automation.ServerAutomation;
import com.urntt.serverlist.automation.ServerAutomationScreen;
import com.urntt.serverlist.automation.SimulatedInput;
import com.urntt.serverlist.automation.SlotClick;
import com.urntt.serverlist.gametest.mixin.WindowAccessor;
import com.urntt.serverlist.mixin.MouseHandlerAccessor;
import com.urntt.serverlist.ui.WidgetRowList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Join actions that press keys and mouse buttons: choosing the keys, and what a real server gets to see from them.
 */
@SuppressWarnings("UnstableApiUsage")
public final class JoinInputsGameTest implements FabricClientGameTest {
	/** A command of the test server that opens a menu, which stays open when the player clicks in it. */
	private static final String MENU_COMMAND = "serverlist-clicks";
	private static final int MENU_SLOT = 5;
	private static final int STACK = 16;
	private static final String DONE = "done";
	private static final String FORWARD = "key.keyboard.w";
	private static final String SNEAK = "key.keyboard.left.shift";
	private static final String LEFT_BUTTON = "key.mouse.left";
	private static final String RIGHT_BUTTON = "key.mouse.right";
	private static final int TIMEOUT_TICKS = 400;
	/** Less than this is standing still. */
	private static final double STANDING = 0.05;

	/** What the test server received, in order. */
	private static final List<String> RECEIVED = new CopyOnWriteArrayList<>();
	/** How many items the player holds, as the server last knew it. */
	private static int held;

	@Override
	public void runTest(final ClientGameTestContext context) {
		TestSupport.resetConfig();
		registerServerSide();
		testRecording(context);
		try (TestDedicatedServerContext server = TestSupport.createServer(context)) {
			ServerData data = TestSupport.serverData(server);
			testInBackground(context, server, data);
			testInMenus(context, server, data);
			testHolding(context, server, data);
		}
		TestSupport.resetConfig();
		context.setScreen(TitleScreen::new);
	}

	private static void registerServerSide() {
		CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) ->
				dispatcher.register(Commands.literal(MENU_COMMAND).executes(command -> {
					RECEIVED.add("open");
					SimpleContainer container = new SimpleContainer(27);
					container.setItem(MENU_SLOT - 1, new ItemStack(Items.COMPASS));
					command.getSource().getPlayerOrException().openMenu(new SimpleMenuProvider(
							(id, inventory, player) -> new RecordingMenu(id, inventory, container), Component.literal("Clicks")));
					return 1;
				})));
		ServerMessageEvents.CHAT_MESSAGE.register((message, sender, bound) -> RECEIVED.add(message.signedContent()));
		UseItemCallback.EVENT.register((player, level, hand) -> {
			if (!level.isClientSide()) {
				RECEIVED.add("use");
			}
			return InteractionResult.PASS;
		});
		AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) -> {
			if (!level.isClientSide() && !"attack".equals(last())) {
				RECEIVED.add("attack");
			}
			return InteractionResult.PASS;
		});
		PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> RECEIVED.add("break"));
		ServerPlayConnectionEvents.JOIN.register((listener, sender, server) -> {
			ServerPlayer player = listener.getPlayer();
			player.getInventory().clearContent();
			player.getInventory().setItem(0, new ItemStack(Items.COMPASS, STACK));
			held = STACK;
			// Looks at the ground, so that the player can mine it.
			listener.teleport(player.getX(), player.getY(), player.getZ(), 0.0F, 90.0F);
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> server.getPlayerList().getPlayers().forEach(player -> {
			int count = player.getInventory().getItem(0).getCount();
			if (count != held) {
				held = count;
				RECEIVED.add("holds " + count);
			}
			player.level().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(8)).forEach(Entity::discard);
		}));
	}

	private static String last() {
		return RECEIVED.isEmpty() ? null : RECEIVED.getLast();
	}

	private static final class RecordingMenu extends ChestMenu {
		private RecordingMenu(final int id, final Inventory inventory, final SimpleContainer container) {
			super(MenuType.GENERIC_9x3, id, inventory, container, 3);
		}

		@Override
		public void clicked(final int slotIndex, final int buttonNum, final ContainerInput containerInput, final Player player) {
			RECEIVED.add("click " + (slotIndex + 1) + " " + containerInput + " " + buttonNum);
			this.sendAllDataToRemote();
		}

		@Override
		public void removed(final Player player) {
			super.removed(player);
			RECEIVED.add("close");
		}
	}

	private static JoinAction input(final String keys, final double delay, final double hold) {
		return new JoinAction(JoinAction.Type.PRESS_INPUT, keys, delay, hold, SlotClick.LEFT);
	}

	private static JoinAction click(final SlotClick click) {
		return new JoinAction(JoinAction.Type.CLICK_MENU_SLOT, Integer.toString(MENU_SLOT), 0, 0, click);
	}

	private static JoinAction text(final String text, final double delay) {
		return new JoinAction(JoinAction.Type.SEND_TEXT, text, delay);
	}

	private static void setActions(final ServerData data, final JoinAction... actions) {
		new ServerAutomation(ReconnectOverride.FOLLOW, JoinTrigger.EVERY_JOIN, List.of(actions)).applyTo(data);
		RECEIVED.clear();
	}

	/** Every key can be chosen, also those that vanilla handles before a screen sees them. */
	private static void testRecording(final ClientGameTestContext context) {
		ServerData data = new ServerData("Recorded", "127.0.0.1", ServerData.Type.OTHER);
		setActions(data, input(FORWARD, 0, 0), click(SlotClick.SHIFT_LEFT));
		context.setScreen(() -> new ServerAutomationScreen(new TitleScreen(), data));
		context.waitTick();
		assertEquals("W", recorded(context), "name of the saved key");

		startRecording(context);
		TestSupport.screenshot(context, "server_automation_recording");
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTick();
		assertEquals("Escape", recorded(context), "recorded Escape");

		boolean fullscreen = context.computeOnClient(client -> client.options.fullscreen().get());
		startRecording(context);
		context.getInput().pressKey(InputConstants.KEY_F11);
		context.waitTick();
		assertEquals("F11", recorded(context), "recorded fullscreen key");
		assertEquals(fullscreen, context.computeOnClient(client -> client.options.fullscreen().get()), "fullscreen after recording its key");

		startRecording(context);
		key(context, InputConstants.KEY_LSHIFT, 1, InputConstants.PRESS);
		key(context, InputConstants.KEY_LSHIFT, 0, InputConstants.RELEASE);
		context.waitTick();
		assertEquals("Left Shift", recorded(context), "recorded Shift alone");

		startRecording(context);
		key(context, InputConstants.KEY_LCONTROL, 1 << 6, InputConstants.PRESS);
		key(context, InputConstants.KEY_Q, 1 << 6, InputConstants.PRESS);
		context.waitTick();
		assertEquals("Left Control + Q", recorded(context), "recorded combination");

		startRecording(context);
		key(context, InputConstants.KEY_RETURN, 0, InputConstants.REPEAT);
		context.runOnClient(client -> ((MouseHandlerAccessor) client.mouseHandler).serverlist$onButton(
				client.getWindow().handle(), new MouseButtonInfo(InputConstants.MOUSE_BUTTON_RIGHT, 1), InputConstants.PRESS));
		context.waitTick();
		assertEquals("Left Shift + Right Button", recorded(context), "recorded mouse button");

		assertEquals("Hold: Unlimited", TestSupport.typeNumber(context, 0, "-1"), "label of holding without a limit");
		assertEquals("Wait: 2.5 s", TestSupport.typeNumber(context, 1, "2.5"), "label of the wait");
		TestSupport.clickButton(context, SlotClick.SHIFT_LEFT.label());
		TestSupport.screenshot(context, "server_automation_recorded");
		context.clickScreenButton("gui.done");
		context.waitForScreen(TitleScreen.class);
		assertEquals(List.of(input(SNEAK + "+" + RIGHT_BUTTON, 2.5, -1), click(SlotClick.SHIFT_RIGHT)),
				ServerAutomation.of(data).actions(), "saved actions");
	}

	private static void startRecording(final ClientGameTestContext context) {
		String keys = recorded(context);
		clickWidget(context, widget -> widget instanceof Button && widget.getMessage().getString().equals(keys));
		context.waitTick();
		assertTrue(context.computeOnClient(client -> ((ServerAutomationScreen) client.gui.screen()).isRecording()), "not recording after clicking the button");
	}

	/** The text of the button that shows the keys, which is the only one that fills its whole line. */
	private static String recorded(final ClientGameTestContext context) {
		return context.computeOnClient(client -> TestSupport.widgets(client).stream()
				.filter(widget -> widget instanceof Button && widget.getWidth() == WidgetRowList.CONTENT_WIDTH)
				.map(widget -> widget.getMessage().getString())
				.filter(text -> !text.equals(ServerAutomationScreen.ADD.getString()))
				.findFirst().orElseThrow());
	}

	/** The test framework sends no modifiers with a key. */
	private static void key(final ClientGameTestContext context, final int key, final int modifiers, final int action) {
		context.runOnClient(client -> client.keyboardHandler.keyPress(
				client.getWindow().handle(), action, new KeyEvent(key, 0, modifiers, action == InputConstants.REPEAT)));
	}

	/** While the window is in the background, vanilla opens the pause menu, which would swallow all input. */
	private static void testInBackground(final ClientGameTestContext context, final TestDedicatedServerContext server, final ServerData data) {
		setActions(data,
				input(FORWARD, 3, 1),
				input(RIGHT_BUTTON, 0, 0),
				input("key.keyboard.left.control+key.keyboard.q", 0, 0),
				input(LEFT_BUTTON, 0, 2),
				text(DONE, 0));
		TestSupport.join(context, data);
		setFocused(context, false);
		context.waitForScreen(PauseScreen.class);
		double start = z(server);
		context.waitFor(client -> RECEIVED.contains("use"), TIMEOUT_TICKS);
		double walked = z(server) - start;
		context.waitFor(client -> DONE.equals(last()), TIMEOUT_TICKS);
		LOGGER.info("Received from the window in the background: {}, walked {} blocks in 1 s", RECEIVED, walked);
		assertEquals(List.of("use", "holds 0", "attack", "break"), RECEIVED.subList(0, 4), "received from the window in the background");
		assertTrue(walked > 3 && walked < 5.5, "holding W for a second moved the player " + walked + " blocks");
		assertTrue(z(server) - start - walked < 0.5, "the player kept walking after W was released");

		// Nothing is held any more, so vanilla may pause again.
		context.waitForScreen(PauseScreen.class);
		setFocused(context, true);
		kick(context, server, "Kicked");
	}

	/** Keys go to a menu the server opened, mouse buttons wait until it is closed, and each way to click a slot is different. */
	private static void testInMenus(final ClientGameTestContext context, final TestDedicatedServerContext server, final ServerData data) {
		setActions(data,
				text("/" + MENU_COMMAND, 0),
				input("key.keyboard.escape", 1, 0),
				text("/" + MENU_COMMAND, 0),
				click(SlotClick.LEFT),
				click(SlotClick.RIGHT),
				click(SlotClick.SHIFT_LEFT),
				click(SlotClick.SHIFT_RIGHT),
				input(RIGHT_BUTTON, 0, 0),
				text(DONE, 0));
		TestSupport.join(context, data);
		context.waitFor(client -> RECEIVED.size() >= 7, TIMEOUT_TICKS);
		context.waitTicks(20);
		String clicked = "click " + MENU_SLOT + " ";
		List<String> expected = List.of("open", "close", "open",
				clicked + "PICKUP 0", clicked + "PICKUP 1", clicked + "QUICK_MOVE 0", clicked + "QUICK_MOVE 1");
		assertEquals(expected, List.copyOf(RECEIVED), "received while the menu is open");
		assertTrue(TestSupport.currentScreen(context) instanceof ContainerScreen, "the menu closed by itself");

		server.runOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().forEach(ServerPlayer::closeContainer));
		context.waitFor(client -> DONE.equals(last()), TIMEOUT_TICKS);
		LOGGER.info("Received from the actions in menus: {}", RECEIVED);
		assertEquals(List.of("close", "use", DONE), RECEIVED.subList(expected.size(), RECEIVED.size()), "received after the menu was closed");
		kick(context, server, "Kicked");
	}

	/** Keys held without a limit: what releases them, and what only interrupts them. */
	private static void testHolding(final ClientGameTestContext context, final TestDedicatedServerContext server, final ServerData data) {
		setActions(data, input(SNEAK, 0, -1), input(FORWARD, 0, -1), text(DONE, 0));
		TestSupport.join(context, data);
		context.waitFor(client -> DONE.equals(last()), TIMEOUT_TICKS);
		context.waitTicks(10);
		assertTrue(sneaking(server), "Shift is not held");
		assertMoving(context, server, true, "while W is held");

		// The player's own screen interrupts it.
		context.getInput().pressKey(client -> client.keyChat);
		context.waitForScreen(ChatScreen.class);
		context.waitTicks(10);
		assertMoving(context, server, false, "while the chat is open");
		assertTrue(!context.computeOnClient(client -> client.hasShiftDown()), "Shift counts as held in the player's screen");
		context.setScreen(() -> null);
		context.waitTicks(10);
		assertTrue(sneaking(server), "Shift is not held again after closing the chat");
		assertMoving(context, server, true, "after closing the chat");

		TestSupport.movePlayer(context, server);
		context.waitTicks(10);
		assertTrue(sneaking(server), "Shift is not held after a proxy moved the player");
		assertEquals(List.of(DONE), List.copyOf(RECEIVED), "received after a proxy moved the player");

		// Pressing the same key takes it over.
		context.getInput().holdKey(InputConstants.KEY_W);
		context.waitTicks(5);
		context.getInput().releaseKey(InputConstants.KEY_W);
		context.waitTicks(10);
		assertMoving(context, server, false, "after the player pressed and released W");
		assertTrue(sneaking(server), "pressing W released Shift");

		ServerListClient.config().setJoinActions(false);
		context.waitTicks(5);
		assertTrue(!sneaking(server), "Shift is held although join actions are turned off");
		ServerListClient.config().setJoinActions(true);
		kick(context, server, "Kicked");

		// Losing the connection releases the keys, so they are not pressed on the next join.
		setActions(data, input(SNEAK, 0, -1), text(DONE, 0));
		TestSupport.join(context, data);
		context.waitFor(client -> DONE.equals(last()), TIMEOUT_TICKS);
		kick(context, server, "Kicked");
		assertTrue(!context.computeOnClient(client -> SimulatedInput.isAnyPressed()), "keys are still held after the connection was lost");
		setActions(data);
		TestSupport.join(context, data);
		context.waitTicks(10);
		assertTrue(!sneaking(server), "Shift is held after joining again");
		kick(context, server, "Kicked");
	}

	private static void assertMoving(final ClientGameTestContext context, final TestDedicatedServerContext server, final boolean moving, final String when) {
		double before = z(server);
		context.waitTicks(20);
		double distance = z(server) - before;
		LOGGER.info("Moved {} blocks in 1 s {}", distance, when);
		assertTrue(distance > STANDING == moving, "moved " + distance + " blocks " + when);
	}

	private static boolean sneaking(final TestDedicatedServerContext server) {
		return server.computeOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().isShiftKeyDown());
	}

	private static double z(final TestDedicatedServerContext server) {
		return server.computeOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().getZ());
	}

	private static void setFocused(final ClientGameTestContext context, final boolean focused) {
		context.runOnClient(client -> {
			assertTrue(client.options.pauseOnLostFocus, "vanilla's default changed: the game does not pause in the background");
			((WindowAccessor) (Object) client.getWindow()).serverlistGametest$setFocused(focused);
		});
	}
}
