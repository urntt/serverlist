package com.urntt.serverlist.reconnect;

import org.jspecify.annotations.Nullable;

/**
 * State that serverlist adds to {@link net.minecraft.client.gui.screens.DisconnectedScreen}. Implemented by a mixin.
 */
public interface DisconnectedScreenExt {
	/** The Reconnect button and countdown, or {@code null} if the screen has none. */
	@Nullable ReconnectControls serverlist$reconnectControls();
}
