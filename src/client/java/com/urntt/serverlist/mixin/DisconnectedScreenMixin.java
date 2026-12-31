package com.urntt.serverlist.mixin;

import com.urntt.serverlist.reconnect.DisconnectedScreenExt;
import com.urntt.serverlist.reconnect.ReconnectControls;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds the Reconnect button above vanilla's button that leads back to the server list. Vanilla's layout places both.
 */
@Mixin(DisconnectedScreen.class)
abstract class DisconnectedScreenMixin extends Screen implements DisconnectedScreenExt {
	@Shadow
	@Final
	private Screen parent;

	@Shadow
	@Final
	private DisconnectionDetails details;

	@Shadow
	@Final
	private LinearLayout layout;

	@Unique
	private @Nullable ReconnectControls serverlist$reconnectControls;

	private DisconnectedScreenMixin(final Component title) {
		super(title);
	}

	/** Vanilla asks whether multiplayer is allowed right before it creates its last button, to pick the label. */
	@Inject(method = "init", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;allowsMultiplayer()Z"))
	private void serverlist$addReconnectButton(final CallbackInfo ci) {
		this.serverlist$reconnectControls = ReconnectControls.addTo(this.layout, this.minecraft, this.parent, this.details.reason());
	}

	@Override
	public @Nullable ReconnectControls serverlist$reconnectControls() {
		return this.serverlist$reconnectControls;
	}
}
