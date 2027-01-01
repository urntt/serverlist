package com.urntt.serverlist.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.network.Connection;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Keeps the reason the server gave for a disconnect, which automatic reconnecting depends on.
 *
 * <p>Vanilla closes the connection on the network thread and stores the reason only afterwards. If the game's main
 * thread notices the closed connection in between, it shows the generic "Disconnected" and the reason is lost. Storing
 * it before closing leaves no such gap; vanilla then stores the same reason again.
 */
@Mixin(Connection.class)
abstract class ConnectionMixin {
	@Shadow
	private @Nullable DisconnectionDetails disconnectionDetails;

	@Inject(
			method = {"disconnect(Lnet/minecraft/network/DisconnectionDetails;)V", "disconnectNonBlocking"},
			at = @At(value = "INVOKE", target = "Lio/netty/channel/Channel;close()Lio/netty/channel/ChannelFuture;"))
	private void serverlist$storeReasonBeforeClosing(final DisconnectionDetails details, final CallbackInfo ci) {
		this.disconnectionDetails = details;
	}

	/**
	 * Without a reason, it was the server that closed the connection, for example because it crashed. Vanilla means to show
	 * "End of stream" then, but drops that reason because the channel is already closed, and shows "Disconnected".
	 */
	@ModifyExpressionValue(
			method = "handleDisconnection(Z)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/network/Connection;getDisconnectionDetails()Lnet/minecraft/network/DisconnectionDetails;"))
	private @Nullable DisconnectionDetails serverlist$nameClosedConnection(final @Nullable DisconnectionDetails details) {
		return details != null ? details : new DisconnectionDetails(Component.translatable("disconnect.endOfStream"));
	}
}
