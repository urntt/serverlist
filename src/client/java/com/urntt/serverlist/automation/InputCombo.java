package com.urntt.serverlist.automation;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;

/**
 * A key or mouse button, and the Shift, Ctrl and Alt keys to hold while pressing it.
 *
 * <p>It is saved as vanilla's names of the keys, for example {@code key.keyboard.left.shift+key.mouse.right}.
 */
public record InputCombo(List<InputConstants.Key> modifiers, InputConstants.Key key) {
	private static final String SEPARATOR = "+";

	/** The keys that count as modifiers, in the order they are pressed, and their bits in vanilla's input events. */
	private static final Map<Integer, Integer> MODIFIER_BITS = new LinkedHashMap<>();

	static {
		MODIFIER_BITS.put(InputConstants.KEY_LSHIFT, 1);
		MODIFIER_BITS.put(InputConstants.KEY_RSHIFT, 1 << 1);
		MODIFIER_BITS.put(InputConstants.KEY_LCONTROL, 1 << 6);
		MODIFIER_BITS.put(InputConstants.KEY_RCONTROL, 1 << 7);
		MODIFIER_BITS.put(InputConstants.KEY_LALT, 1 << 8);
		MODIFIER_BITS.put(InputConstants.KEY_RALT, 1 << 9);
	}

	public InputCombo {
		modifiers = List.copyOf(modifiers);
	}

	/**
	 * What the player pressed.
	 *
	 * @param modifierBits the modifiers of vanilla's input event, which include {@code key} if it is a modifier itself
	 */
	static InputCombo pressed(final InputConstants.Key key, final int modifierBits) {
		List<InputConstants.Key> modifiers = new ArrayList<>();
		MODIFIER_BITS.forEach((value, bit) -> {
			InputConstants.Key modifier = InputConstants.Type.KEYBOARD.getOrCreate(value);
			if ((modifierBits & bit) != 0 && !modifier.equals(key)) {
				modifiers.add(modifier);
			}
		});
		return new InputCombo(modifiers, key);
	}

	/** Reads a saved value, or returns nothing if it does not name keys. */
	static Optional<InputCombo> parse(final String value) {
		List<InputConstants.Key> keys = new ArrayList<>();
		for (String name : value.split(Pattern.quote(SEPARATOR), -1)) {
			try {
				keys.add(InputConstants.getKey(name));
			} catch (IllegalArgumentException e) {
				return Optional.empty();
			}
		}
		InputConstants.Key key = keys.removeLast();
		if (key.equals(InputConstants.UNKNOWN) || !keys.stream().allMatch(InputCombo::isModifier)) {
			return Optional.empty();
		}
		return Optional.of(new InputCombo(keys, key));
	}

	/** The value to save. */
	String serialize() {
		return this.keys().stream().map(InputConstants.Key::getName).collect(Collectors.joining(SEPARATOR));
	}

	/** The names of the keys as vanilla's Controls screen shows them. */
	Component label() {
		return ComponentUtils.formatList(this.keys(), Component.literal(" + "), InputConstants.Key::getDisplayName);
	}

	boolean isMouseButton() {
		return this.key.getType() == InputConstants.Type.MOUSE;
	}

	/** All keys in the order they are pressed. */
	List<InputConstants.Key> keys() {
		List<InputConstants.Key> keys = new ArrayList<>(this.modifiers);
		keys.add(this.key);
		return keys;
	}

	static boolean isModifier(final InputConstants.Key key) {
		return modifierBit(key) != 0;
	}

	/** The bit of {@code key} in the modifiers of vanilla's input events, or 0 if it is no modifier. */
	static int modifierBit(final InputConstants.Key key) {
		return key.getType() == InputConstants.Type.KEYBOARD ? MODIFIER_BITS.getOrDefault(key.getValue(), 0) : 0;
	}
}
