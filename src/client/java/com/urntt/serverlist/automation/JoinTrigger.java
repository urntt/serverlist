package com.urntt.serverlist.automation;

import com.mojang.serialization.Codec;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;

/**
 * When a server's join actions run.
 */
public enum JoinTrigger implements StringRepresentable {
	EVERY_JOIN("every_join", "everyJoin"),
	/** Only after the mod reconnected automatically, for actions that bring the player back to where they were. */
	AFTER_RECONNECT("after_reconnect", "afterReconnect");

	public static final Codec<JoinTrigger> CODEC = StringRepresentable.fromEnum(JoinTrigger::values);

	private final String serializedName;
	private final String key;

	JoinTrigger(final String serializedName, final String key) {
		this.serializedName = serializedName;
		this.key = key;
	}

	Component label() {
		return Component.translatable(AutomationKeys.TRIGGER + "." + this.key);
	}

	Component description() {
		return Component.translatable(AutomationKeys.TRIGGER + "." + this.key + AutomationKeys.TOOLTIP);
	}

	@Override
	public String getSerializedName() {
		return this.serializedName;
	}
}
