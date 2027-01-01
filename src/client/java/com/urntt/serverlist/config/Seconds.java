package com.urntt.serverlist.config;

import net.minecraft.SharedConstants;
import net.minecraft.network.chat.Component;

/**
 * Durations in the settings. They are in seconds and can have decimals, but the game only acts once per tick.
 */
public final class Seconds {
	private Seconds() {
	}

	/** The nearest number of ticks. A negative duration, which has no end, stays negative. */
	public static long toTicks(final double seconds) {
		return seconds < 0 ? -1 : Math.round(seconds * SharedConstants.TICKS_PER_SECOND);
	}

	public static Component label(final double seconds) {
		return Component.translatable(SettingKeys.SECONDS, NumberRules.format(seconds));
	}
}
