package com.urntt.serverlist.mixin;

import com.urntt.serverlist.automation.ServerSession;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.TransferState;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Remembers which server the player connects to. Injected after vanilla has refused a second connection attempt. A
 * transfer to another server is part of the session it started in.
 */
@Mixin(ConnectScreen.class)
abstract class ConnectScreenMixin {
	@Inject(method = "startConnecting", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;prepareForMultiplayer()V"))
	private static void serverlist$startSession(
			final Screen parent, final Minecraft minecraft, final ServerAddress hostAndPort, final ServerData data,
			final boolean isQuickPlay, final @Nullable TransferState transferState, final CallbackInfo ci) {
		if (transferState == null) {
			ServerSession.start(data);
		}
	}
}
