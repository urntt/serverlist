package com.urntt.serverlist.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.urntt.serverlist.automation.ServerAutomation;
import com.urntt.serverlist.automation.ServerDataExt;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Attaches the per-server settings to a server and saves them with it in {@code servers.dat}.
 */
@Mixin(ServerData.class)
abstract class ServerDataMixin implements ServerDataExt {
	@Unique
	private ServerAutomation serverlist$automation = ServerAutomation.DEFAULT;

	@ModifyReturnValue(method = "write", at = @At("RETURN"))
	private CompoundTag serverlist$writeAutomation(final CompoundTag tag) {
		this.serverlist$automation.write(tag);
		return tag;
	}

	@ModifyReturnValue(method = "read", at = @At("RETURN"))
	private static ServerData serverlist$readAutomation(final ServerData server, final CompoundTag tag) {
		ServerAutomation.read(tag, server.name).applyTo(server);
		return server;
	}

	/**
	 * Covers {@code copyFrom} as well, which starts with this method. Vanilla uses them to hand a server to the Edit
	 * Server screen, and to turn an entry it kept from an earlier direct connection into the one the player adds.
	 */
	@Inject(method = "copyNameIconFrom", at = @At("TAIL"))
	private void serverlist$copyAutomation(final ServerData other, final CallbackInfo ci) {
		this.serverlist$automation = ServerAutomation.of(other);
	}

	@Override
	public ServerAutomation serverlist$automation() {
		return this.serverlist$automation;
	}

	@Override
	public void serverlist$setAutomation(final ServerAutomation automation) {
		this.serverlist$automation = automation;
	}
}
