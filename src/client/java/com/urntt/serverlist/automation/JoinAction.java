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
 * @param value        the text to send, or the number of the slot, counted from 1
 * @param delaySeconds how long to wait once the step can run
 */
public record JoinAction(Type type, String value, double delaySeconds) {
	/** Which delays are possible; 0 runs the action as soon as it can run. */
	public static final NumberRules DELAY_SECONDS = new NumberRules(0, 60, false, false);
	/** Vanilla's limit for a chat message or a command typed in the chat. */
	public static final int MAX_TEXT_LENGTH = SharedConstants.MAX_CHAT_LENGTH;
	/** The slots of the largest menu a server can open, a double chest. */
	public static final int MAX_MENU_SLOTS = 54;
	/** Text that starts with this is sent as a command. */
	private static final String COMMAND_PREFIX = "/";

	public static final Codec<JoinAction> CODEC = RecordCodecBuilder.<JoinAction>create(instance -> instance.group(
			Type.CODEC.fieldOf("type").forGetter(JoinAction::type),
			Codec.STRING.fieldOf("value").forGetter(JoinAction::value),
			Codec.DOUBLE.optionalFieldOf("delay", 0.0).forGetter(JoinAction::delaySeconds)
	).apply(instance, JoinAction::new)).validate(action -> action.isValid()
			? DataResult.success(action)
			: DataResult.error(() -> "Invalid join action " + action.type.getSerializedName()));

	/** Strips the value, because a space before the slash would send a command, and a password in it, to the chat. */
	public JoinAction {
		value = value.strip();
	}

	/** Whether the value is complete and valid for the type, and the delay is possible. */
	public boolean isValid() {
		return this.type.accepts(this.value) && DELAY_SECONDS.accepts(this.delaySeconds);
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

	/** Leaves the value out, because it can hold a password, for example in {@code /login}. */
	@Override
	public String toString() {
		return "JoinAction[type=" + this.type.getSerializedName() + ", delaySeconds=" + this.delaySeconds + "]";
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

		/** Left-clicks a slot of the menu the server opened. */
		CLICK_MENU_SLOT("click_menu_slot", "clickMenuSlot") {
			@Override
			boolean accepts(final String value) {
				return isSlot(value, MAX_MENU_SLOTS);
			}

			@Override
			public Component hint() {
				return Component.translatable(AutomationKeys.SLOT_HINT, MAX_MENU_SLOTS);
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

		/** What to enter, shown in the empty field. */
		public abstract Component hint();

		public Component label() {
			return Component.translatable(AutomationKeys.ACTION + "." + this.key);
		}

		public Component description() {
			return Component.translatable(AutomationKeys.ACTION + "." + this.key + AutomationKeys.TOOLTIP);
		}

		/** Whether the value is a slot number rather than text. */
		public boolean usesSlot() {
			return this != SEND_TEXT;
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
