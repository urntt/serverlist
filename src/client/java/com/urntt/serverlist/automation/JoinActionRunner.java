package com.urntt.serverlist.automation;

import com.urntt.serverlist.ServerListClient;
import com.urntt.serverlist.config.Seconds;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.component.SwingAnimation;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Runs a server's join actions, one after another, once per {@link ServerSession}.
 *
 * <p>A proxy that moves the player to another of its servers, and a server that transfers the player, make the client
 * join again within the same session. That does not start the actions again, but actions that are still running go on
 * there, because a join action may be what caused the move.
 *
 * <p>Once the world is shown, each action first waits until it can run: until the item is in the hotbar, or the menu is
 * open and has an item in the slot. It then waits for its own delay. If an action cannot run within {@link
 * #WAIT_LIMIT_TICKS}, it and the actions after it are skipped, because they usually build on each other.
 *
 * <p>An action that holds a key for some time finishes when the time is over. If it holds the key without a limit, the
 * next action follows at once, and the key stays pressed until the session ends.
 *
 * <p>What an action sends is never logged or shown, because it can be a password.
 */
public final class JoinActionRunner {
	/** How long an action may wait until it can run: ten seconds. */
	public static final int WAIT_LIMIT_TICKS = 10 * SharedConstants.TICKS_PER_SECOND;

	private static final Logger LOGGER = LoggerFactory.getLogger(ServerListClient.MOD_ID);

	/** The last session that was joined, whose actions therefore started already. */
	private static @Nullable ServerSession joined;
	private static @Nullable JoinActionRunner running;

	private final ServerSession session;
	private final List<JoinAction> actions;
	private int index;
	/** Ticks for which the current action could not run yet. */
	private int waitedTicks;
	/** Ticks for which the current action could run without interruption. */
	private int readyTicks;
	/** The keys that the previous action still holds, which the current action waits for. */
	private @Nullable SimulatedInput holding;

	private JoinActionRunner(final ServerSession session, final List<JoinAction> actions) {
		this.session = session;
		this.actions = actions;
	}

	public static void register() {
		ClientPlayConnectionEvents.JOIN.register((listener, sender, client) -> onJoin());
		// At the start of a tick, because vanilla handles key presses in the middle of one.
		SimulatedInput.register();
		ClientTickEvents.START_CLIENT_TICK.register(JoinActionRunner::tick);
	}

	private static void onJoin() {
		ServerSession session = ServerSession.current();
		if (session == null || session == joined) {
			return;
		}
		joined = session;
		running = null;

		ServerAutomation automation = ServerAutomation.of(session.server());
		if (!ServerListClient.settings().joinActions() || automation.actions().isEmpty()
				|| automation.trigger() == JoinTrigger.AFTER_RECONNECT && !session.automatic()) {
			return;
		}
		LOGGER.info("Running {} join actions", automation.actions().size());
		running = new JoinActionRunner(session, automation.actions());
	}

	private static void tick(final Minecraft minecraft) {
		if (joined == null || joined != ServerSession.current() || !ServerListClient.settings().joinActions()
				|| minecraft.gui.screen() instanceof DisconnectedScreen) {
			running = null;
			SimulatedInput.releaseAll(minecraft);
			return;
		}
		if (running == null) {
			return;
		}
		// No world is shown while it loads and while a proxy or a transfer moves the player to another server. That time
		// does not count as waiting, however long it takes, and the action's delay starts again afterwards. The same goes
		// for loading a server's resource pack, but only for actions that vanilla would ignore meanwhile.
		if (minecraft.level == null || minecraft.player == null || minecraft.gameMode == null
				|| minecraft.gui.screen() instanceof LevelLoadingScreen || running.waitsForOverlay(minecraft)) {
			running.readyTicks = 0;
		} else if (running.advance(minecraft, minecraft.player)) {
			running = null;
		}
	}

	private boolean waitsForOverlay(final Minecraft minecraft) {
		return this.actions.get(this.index).type() == JoinAction.Type.PRESS_INPUT && minecraft.gui.overlay() != null;
	}

	/** Runs one tick of the current action and returns whether all actions are finished. */
	private boolean advance(final Minecraft minecraft, final LocalPlayer player) {
		if (this.holding != null && this.holding.isPressed()) {
			return false;
		}
		this.holding = null;

		JoinAction action = this.actions.get(this.index);
		if (!canRun(minecraft, player, action)) {
			this.readyTicks = 0;
			if (++this.waitedTicks < WAIT_LIMIT_TICKS) {
				return false;
			}
			minecraft.gui.hud.getChat().addClientSystemMessage(Component.translatable(AutomationKeys.TIMED_OUT,
					this.index + 1, action.type().label(), WAIT_LIMIT_TICKS / SharedConstants.TICKS_PER_SECOND));
			return true;
		}

		if (this.readyTicks++ < Seconds.toTicks(action.delaySeconds())) {
			return false;
		}
		if (action.type() == JoinAction.Type.PRESS_INPUT && !SimulatedInput.closeAutomaticPause(minecraft)) {
			return false;
		}
		this.run(minecraft, player, action);
		this.readyTicks = 0;
		this.waitedTicks = 0;
		return ++this.index == this.actions.size();
	}

	/**
	 * Whether {@code action} can run now. For most actions, this looks at the open menu instead of the open screen, because
	 * the pause menu opens by itself while the game's window is in the background.
	 */
	private static boolean canRun(final Minecraft minecraft, final LocalPlayer player, final JoinAction action) {
		return switch (action.type()) {
			case SEND_TEXT -> true;
			case USE_HOTBAR_ITEM -> !hasServerMenu(player) && !player.getInventory().getItem(action.slotIndex()).isEmpty();
			case CLICK_MENU_SLOT -> hasServerMenu(player) && hasMenuItem(player, action.slotIndex());
			case PRESS_INPUT -> SimulatedInput.canPress(minecraft, player, action.input());
		};
	}

	private static boolean hasServerMenu(final LocalPlayer player) {
		return player.containerMenu.containerId != InventoryMenu.CONTAINER_ID;
	}

	/** Whether the open menu itself, not the player's inventory below it, has an item in the slot. */
	private static boolean hasMenuItem(final LocalPlayer player, final int slotIndex) {
		AbstractContainerMenu menu = player.containerMenu;
		if (slotIndex >= menu.slots.size()) {
			return false;
		}
		Slot slot = menu.getSlot(slotIndex);
		return slot.container != player.getInventory() && slot.hasItem();
	}

	private void run(final Minecraft minecraft, final LocalPlayer player, final JoinAction action) {
		switch (action.type()) {
			case SEND_TEXT -> {
				if (action.isCommand()) {
					player.connection.sendCommand(action.command());
				} else {
					player.connection.sendChat(action.value());
				}
			}
			case USE_HOTBAR_ITEM -> {
				player.getInventory().setSelectedSlot(action.slotIndex());
				// What Minecraft.startUseItem does for a right-click into the air.
				InteractionHand hand = InteractionHand.MAIN_HAND;
				SwingAnimation swingAnimation = player.getItemInHand(hand).getInteractAnimation();
				if (minecraft.gameMode.useItem(player, hand) instanceof InteractionResult.Success success) {
					if (success.swingSource() == InteractionResult.SwingSource.PREDICTED) {
						player.swing(hand, swingAnimation, false);
					}
					player.itemUsed(hand);
				}
			}
			case CLICK_MENU_SLOT -> minecraft.gameMode.handleContainerInput(
					player.containerMenu.containerId, action.slotIndex(), action.click().button(), action.click().input(), player);
			case PRESS_INPUT -> {
				SimulatedInput input = SimulatedInput.press(minecraft, action.input(), action.holdSeconds());
				this.holding = action.holdSeconds() < 0 ? null : input;
			}
		}
	}
}
