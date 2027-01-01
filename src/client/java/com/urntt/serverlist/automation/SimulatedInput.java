package com.urntt.serverlist.automation;

import com.mojang.blaze3d.platform.InputConstants;
import com.urntt.serverlist.config.Seconds;
import com.urntt.serverlist.mixin.MouseHandlerAccessor;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.inventory.InventoryMenu;
import org.jspecify.annotations.Nullable;
import org.lwjgl.sdl.SDLKeyboard;

/**
 * Keys or a mouse button that the mod keeps pressed for the player.
 *
 * <p>They go through the same methods as the player's own input, so they reach vanilla's and other mods' key bindings
 * and an open menu. They are pressed at the start of a tick and released at the end of one, so vanilla handles even the
 * shortest press, and the game's window need not be in the foreground.
 *
 * <p>Vanilla releases all keys when a screen opens. Keys that are still held then are pressed again once the screen is
 * closed.
 */
public final class SimulatedInput {
	/** Vanilla ignores attacks for this many ticks after the player hit nothing. */
	private static final int MISS_TICKS = 10;
	private static final int UNTIL_RELEASED = -1;

	/** What is pressed now. */
	private static final List<SimulatedInput> PRESSED = new ArrayList<>();
	/** Whether the input that vanilla handles right now comes from this class and not from the player. */
	private static boolean sending;
	/** The pause menu that opened by itself because the window is in the background. */
	private static @Nullable Screen automaticPause;

	private final InputCombo combo;
	private long ticksLeft;
	/** The menu the keys were pressed in, or {@code null} for the world. */
	private @Nullable Screen screen;

	private SimulatedInput(final InputCombo combo, final long ticks, final @Nullable Screen screen) {
		this.combo = combo;
		this.ticksLeft = ticks;
		this.screen = screen;
	}

	static void register() {
		ClientTickEvents.START_CLIENT_TICK.register(SimulatedInput::pressAgain);
		ClientTickEvents.END_CLIENT_TICK.register(SimulatedInput::countDown);
	}

	/**
	 * Whether {@code combo} can be pressed now. Keys also go to a menu the server opened, for example to close it with
	 * Escape. Mouse buttons would click wherever the cursor is, so they wait until the menu is closed. The player's own
	 * screens are left alone, but the pause menu that opened by itself is not one of them.
	 */
	static boolean canPress(final Minecraft minecraft, final LocalPlayer player, final InputCombo combo) {
		Screen screen = minecraft.gui.screen();
		return screen == null || screen == automaticPause || !combo.isMouseButton() && isServerMenu(screen, player);
	}

	private static boolean isServerMenu(final Screen screen, final LocalPlayer player) {
		return screen instanceof MenuAccess<?> access && access.getMenu() == player.containerMenu
				&& player.containerMenu.containerId != InventoryMenu.CONTAINER_ID;
	}

	/**
	 * Closes the pause menu that opened by itself.
	 *
	 * @return whether the world is shown now, or a screen other than the pause menu was open before
	 */
	static boolean closeAutomaticPause(final Minecraft minecraft) {
		if (automaticPause == null || minecraft.gui.screen() != automaticPause) {
			return true;
		}
		minecraft.gui.setScreen(null);
		// Vanilla may show a screen again that the pause menu had replaced.
		return minecraft.gui.screen() == null;
	}

	/**
	 * Presses {@code combo}.
	 *
	 * @param holdSeconds how long; 0 for the shortest possible press, a negative number until something releases it
	 */
	static SimulatedInput press(final Minecraft minecraft, final InputCombo combo, final double holdSeconds) {
		long ticks = holdSeconds < 0 ? UNTIL_RELEASED : Math.max(1, Seconds.toTicks(holdSeconds));
		SimulatedInput input = new SimulatedInput(combo, ticks, minecraft.gui.screen());
		PRESSED.add(input);
		int modifiers = 0;
		for (InputConstants.Key key : combo.keys()) {
			modifiers |= InputCombo.modifierBit(key);
			send(minecraft, key, modifiers, InputConstants.PRESS);
		}
		allowAttack(minecraft);
		return input;
	}

	boolean isPressed() {
		return PRESSED.contains(this);
	}

	static void releaseAll(final Minecraft minecraft) {
		for (SimulatedInput input : List.copyOf(PRESSED)) {
			input.release(minecraft, input.combo.keys());
		}
	}

	private void release(final Minecraft minecraft, final List<InputConstants.Key> keys) {
		PRESSED.remove(this);
		Screen current = minecraft.gui.screen();
		if (current != null && current != this.screen) {
			// Vanilla released the keys when the screen opened.
			return;
		}
		int modifiers = keys.stream().mapToInt(InputCombo::modifierBit).sum();
		for (InputConstants.Key key : keys.reversed()) {
			modifiers &= ~InputCombo.modifierBit(key);
			send(minecraft, key, modifiers, InputConstants.RELEASE);
		}
	}

	private static void send(final Minecraft minecraft, final InputConstants.Key key, final int modifiers, final int action) {
		long window = minecraft.getWindow().handle();
		sending = true;
		try {
			if (key.getType() == InputConstants.Type.MOUSE) {
				MouseHandlerAccessor mouse = (MouseHandlerAccessor) minecraft.mouseHandler;
				MouseButtonInfo playersButton = mouse.serverlist$activeButton();
				mouse.serverlist$onButton(window, new MouseButtonInfo(key.getValue(), modifiers), action);
				// Otherwise moving the mouse in a screen that opens later would count as dragging.
				mouse.serverlist$setActiveButton(playersButton);
			} else {
				int keycode = SDLKeyboard.SDL_GetKeyFromScancode(key.getValue(), (short) 0, false);
				minecraft.keyboardHandler.keyPress(window, action, new KeyEvent(key.getValue(), keycode, modifiers, false));
			}
		} finally {
			sending = false;
		}
	}

	/** Holds the keys down again that vanilla released for a screen that is closed now. */
	private static void pressAgain(final Minecraft minecraft) {
		if (PRESSED.isEmpty() || minecraft.player == null || minecraft.gui.screen() != null || minecraft.gui.overlay() != null) {
			return;
		}
		for (SimulatedInput input : PRESSED) {
			input.screen = null;
			for (KeyMapping mapping : minecraft.options.keyMappings) {
				if (!mapping.isDown() && input.combo.keys().stream().anyMatch(mapping::matches)) {
					mapping.setDown(true);
				}
			}
		}
		allowAttack(minecraft);
	}

	/**
	 * After a screen was closed and when a click grabs the cursor, vanilla ignores attacks until the button is released,
	 * because the player may not have meant to attack. That does not apply here.
	 */
	private static void allowAttack(final Minecraft minecraft) {
		if (minecraft.missTime > MISS_TICKS) {
			minecraft.missTime = 0;
		}
	}

	private static void countDown(final Minecraft minecraft) {
		for (SimulatedInput input : List.copyOf(PRESSED)) {
			if (input.ticksLeft != UNTIL_RELEASED && --input.ticksLeft <= 0) {
				input.release(minecraft, input.combo.keys());
			}
		}
	}

	/** Called for every key and mouse button that is pressed. Pressing a held key takes it over from the mod. */
	public static void onPress(final Minecraft minecraft, final InputConstants.Key key) {
		if (sending || PRESSED.isEmpty() || minecraft.gui.screen() != null) {
			return;
		}
		for (SimulatedInput input : List.copyOf(PRESSED)) {
			if (input.combo.key().equals(key)) {
				input.release(minecraft, input.combo.modifiers());
			}
		}
	}

	/** Whether the keyboard key with this code is pressed, as far as the open screen or the world is concerned. */
	public static boolean isKeyPressed(final int value) {
		if (PRESSED.isEmpty()) {
			return false;
		}
		InputConstants.Key key = InputConstants.Type.KEYBOARD.getOrCreate(value);
		Screen current = Minecraft.getInstance().gui.screen();
		return PRESSED.stream().anyMatch(input -> input.screen == current && input.combo.keys().contains(key));
	}

	public static boolean isAnyPressed() {
		return !PRESSED.isEmpty();
	}

	/**
	 * Called when vanilla is about to open the pause menu because the window is in the background. That would release the
	 * keys, so it has to wait.
	 */
	public static void pauseInBackground(final Minecraft minecraft, final Runnable pause) {
		if (isAnyPressed()) {
			return;
		}
		boolean worldShown = minecraft.gui.screen() == null;
		pause.run();
		if (worldShown) {
			automaticPause = minecraft.gui.screen();
		}
	}
}
