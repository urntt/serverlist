package com.urntt.serverlist.gametest.mixin;

import com.urntt.serverlist.automation.ServerSession;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Lets the tests skip most of the minute after which a session counts as stable. */
@Mixin(value = ServerSession.class, remap = false)
public interface ServerSessionAccessor {
	@Accessor("onlineTicks")
	void serverlistGametest$setOnlineTicks(int ticks);
}
