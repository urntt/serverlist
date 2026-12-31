package com.urntt.serverlist.automation;

/**
 * The per-server settings that serverlist adds to {@link net.minecraft.client.multiplayer.ServerData}. Implemented by
 * a mixin.
 */
public interface ServerDataExt {
	ServerAutomation serverlist$automation();

	void serverlist$setAutomation(ServerAutomation automation);
}
