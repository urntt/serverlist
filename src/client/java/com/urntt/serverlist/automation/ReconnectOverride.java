package com.urntt.serverlist.automation;

import com.mojang.serialization.Codec;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;

/**
 * A server's own choice whether to reconnect to it automatically. The disconnect reason has to match either way.
 */
public enum ReconnectOverride implements StringRepresentable {
	/** Follow the mod's setting. */
	FOLLOW("follow"),
	ON("on"),
	OFF("off");

	public static final Codec<ReconnectOverride> CODEC = StringRepresentable.fromEnum(ReconnectOverride::values);

	private final String serializedName;

	ReconnectOverride(final String serializedName) {
		this.serializedName = serializedName;
	}

	/** Whether to reconnect automatically, given the mod's setting. */
	public boolean resolve(final boolean global) {
		return switch (this) {
			case FOLLOW -> global;
			case ON -> true;
			case OFF -> false;
		};
	}

	/** The label of this choice; following the mod's setting names its current value. */
	Component label(final boolean global) {
		return switch (this) {
			case FOLLOW -> Component.translatable(AutomationKeys.RECONNECT + ".follow", onOff(global));
			case ON, OFF -> onOff(this == ON);
		};
	}

	private static Component onOff(final boolean value) {
		return value ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF;
	}

	@Override
	public String getSerializedName() {
		return this.serializedName;
	}
}
