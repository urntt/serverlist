package com.urntt.serverlist.automation;

import com.urntt.serverlist.ServerListClient;
import com.urntt.serverlist.api.ServerInfoScreenContext;
import com.urntt.serverlist.api.ServerInfoScreenExtension;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;

/**
 * Adds the button that opens the per-server settings to the Add/Edit Server screen, through the mod's own API.
 */
public final class AutomationServerInfoExtension implements ServerInfoScreenExtension {
	public static final Component OPEN = Component.translatable(AutomationKeys.OPEN);

	@Override
	public void init(final ServerInfoScreenContext context) {
		if (!ServerListClient.settings().enabled()) {
			return;
		}
		ServerData server = context.serverData();
		context.addRow(Button.builder(OPEN,
				button -> Minecraft.getInstance().gui.setScreen(new ServerAutomationScreen(context.screen(), server))).build());

		// Vanilla overwrites the name and address when the player presses Done, before the save action runs.
		String name = server.name;
		String ip = server.ip;
		context.onSave(() -> ServerSession.serverChanged(name, ip, ServerAutomation.of(server)));
	}
}
