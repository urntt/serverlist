package com.urntt.serverlist.automation;

import com.mojang.serialization.Codec;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.inventory.ContainerInput;

/**
 * How a join action clicks a slot of a menu. Some servers' menus do something else for each way.
 */
public enum SlotClick implements StringRepresentable {
	LEFT("left", "left", ContainerInput.PICKUP, 0),
	RIGHT("right", "right", ContainerInput.PICKUP, 1),
	SHIFT_LEFT("shift_left", "shiftLeft", ContainerInput.QUICK_MOVE, 0),
	SHIFT_RIGHT("shift_right", "shiftRight", ContainerInput.QUICK_MOVE, 1);

	public static final Codec<SlotClick> CODEC = StringRepresentable.fromEnum(SlotClick::values);

	private final String serializedName;
	private final String key;
	private final ContainerInput input;
	private final int button;

	SlotClick(final String serializedName, final String key, final ContainerInput input, final int button) {
		this.serializedName = serializedName;
		this.key = key;
		this.input = input;
		this.button = button;
	}

	/** What vanilla sends to the server for this click. */
	ContainerInput input() {
		return this.input;
	}

	/** The mouse button as vanilla sends it: 0 for left, 1 for right. */
	int button() {
		return this.button;
	}

	public Component label() {
		return Component.translatable(AutomationKeys.CLICK + "." + this.key);
	}

	@Override
	public String getSerializedName() {
		return this.serializedName;
	}
}
