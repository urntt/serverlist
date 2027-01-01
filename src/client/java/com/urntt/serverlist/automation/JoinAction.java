package com.urntt.serverlist.automation;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.urntt.serverlist.config.NumberRules;
import net.minecraft.SharedConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
import net.minecraft.util.StringUtil;
import net.minecraft.world.entity.player.Inventory;

/**
 * One step of what the mod does for the player after joining a server.
 *
 * @param value        the text to send, the number of the slot, counted from 1, or the keys to press
 * @param delaySeconds how long to wait once the step can run
 * @param holdSeconds  how long to keep the keys pressed; always 0 for other types
 * @param click        how to click the menu slot; always the default for other types
 */
public record JoinAction(Type type, String value, double delaySeconds, double holdSeconds, SlotClick click) {
	/** Which delays are possible; 0 runs the action as soon as it can run. */
	public static final NumberRules DELAY_SECONDS = new NumberRules(0, 60, false, false);
	/** How long keys can be held: 0 presses them once, and a negative number holds them until something releases them. */
	public static final NumberRules HOLD_SECONDS = new NumberRules(0, 60, false, true);
	/** Vanilla's limit for a chat message or a command typed in the chat. */
	public static final int MAX_TEXT_LENGTH = SharedConstants.MAX_CHAT_LENGTH;
	/** The slots of the largest menu a server can open, a double chest. */
	public static final int MAX_MENU_SLOTS = 54;
	/** Text that starts with this is sent as a command. */
	private static final String COMMAND_PREFIX = "/";

	public static final Codec<JoinAction> CODEC = RecordCodecBuilder.<JoinAction>create(instance -> instance.group(
			Type.CODEC.fieldOf("type").forGetter(JoinAction::type),
			Codec.STRING.fieldOf("value").forGetter(JoinAction::value),
			Codec.DOUBLE.optionalFieldOf("delay", 0.0).forGetter(JoinAction::delaySeconds),
			Codec.DOUBLE.optionalFieldOf("hold", 0.0).forGetter(JoinAction::holdSeconds),
			SlotClick.CODEC.optionalFieldOf("click", SlotClick.LEFT).forGetter(JoinAction::click)
	).apply(instance, JoinAction::new)).validate(action -> action.isValid()
			? DataResult.success(action)
			: DataResult.error(() -> "Invalid join action " + action.type.getSerializedName()));

	/** Strips the value, because a space before the slash would send a command, and a password in it, to the chat. */
	public JoinAction {
		value = value.strip();
		holdSeconds = type == Type.PRESS_INPUT ? holdSeconds : 0.0;
		click = type == Type.CLICK_MENU_SLOT ? click : SlotClick.LEFT;
	}

	/** An action that presses keys once and left-clicks slots. */
	public JoinAction(final Type type, final String value, final double delaySeconds) {
		this(type, value, delaySeconds, 0.0, SlotClick.LEFT);
	}

	/** Whether the value is complete and valid for the type, and the times are possible. */
	public boolean isValid() {
		return this.type.accepts(this.value) && DELAY_SECONDS.accepts(this.delaySeconds) && HOLD_SECONDS.accepts(this.holdSeconds);
	}

	/** Whether the text is a command rather than a chat message. */
	boolean isCommand() {
		return this.value.startsWith(COMMAND_PREFIX);
	}

	/** The command without its slash. */
	String command() {
		return this.value.substring(COMMAND_PREFIX.length());
	}

	/** The slot's index in the hotbar or the menu, counted from 0. */
	int slotIndex() {
		return Integer.parseInt(this.value) - 1;
	}

	/** The keys to press. */
	InputCombo input() {
		return InputCombo.parse(this.value).orElseThrow();
	}

	/** Leaves the value out, because it can hold a password, for example in {@code /login}. */
	@Override
	public String toString() {
		return "JoinAction[type=" + this.type.getSerializedName() + ", delaySeconds=" + this.delaySeconds
				+ ", holdSeconds=" + this.holdSeconds + ", click=" + this.click.getSerializedName() + "]";
	}

	public enum Type implements StringRepresentable {
		/** Sends a chat message, or a command if the text starts with a slash. */
		SEND_TEXT("send_text", "sendText") {
			@Override
			boolean accepts(final String value) {
				return !value.isBlank() && !value.equals(COMMAND_PREFIX) && value.length() <= MAX_TEXT_LENGTH
						&& value.chars().allMatch(StringUtil::isAllowedChatCharacter);
			}

			@Override
			public Component hint() {
				return Component.translatable(AutomationKeys.TEXT_HINT);
			}
		},

		/** Selects a hotbar slot and uses its item once, like a right-click into the air. */
		USE_HOTBAR_ITEM("use_hotbar_item", "useHotbarItem") {
			@Override
			boolean accepts(final String value) {
				return isSlot(value, Inventory.SELECTION_SIZE);
			}

			@Override
			public Component hint() {
				return Component.translatable(AutomationKeys.SLOT_HINT, Inventory.SELECTION_SIZE);
			}
		},

		/** Clicks a slot of the menu the server opened. */
		CLICK_MENU_SLOT("click_menu_slot", "clickMenuSlot") {
			@Override
			boolean accepts(final String value) {
				return isSlot(value, MAX_MENU_SLOTS);
			}

			@Override
			public Component hint() {
				return Component.translatable(AutomationKeys.SLOT_HINT, MAX_MENU_SLOTS);
			}
		},

		/** Presses a key or mouse button, in the world or in the menu the server opened. */
		PRESS_INPUT("press_input", "pressInput") {
			@Override
			boolean accepts(final String value) {
				return InputCombo.parse(value).isPresent();
			}

			@Override
			public Component hint() {
				return Component.translatable(AutomationKeys.KEY_HINT);
			}
		};

		public static final Codec<Type> CODEC = StringRepresentable.fromEnum(Type::values);

		private final String serializedName;
		private final String key;

		Type(final String serializedName, final String key) {
			this.serializedName = serializedName;
			this.key = key;
		}

		abstract boolean accepts(String value);

		/** What to enter, shown while nothing is entered. */
		public abstract Component hint();

		public Component label() {
			return Component.translatable(AutomationKeys.ACTION + "." + this.key);
		}

		public Component description() {
			return Component.translatable(AutomationKeys.ACTION + "." + this.key + AutomationKeys.TOOLTIP);
		}

		@Override
		public String getSerializedName() {
			return this.serializedName;
		}

		private static boolean isSlot(final String value, final int slots) {
			try {
				int slot = Integer.parseInt(value);
				return slot >= 1 && slot <= slots;
			} catch (NumberFormatException e) {
				return false;
			}
		}
	}
}
