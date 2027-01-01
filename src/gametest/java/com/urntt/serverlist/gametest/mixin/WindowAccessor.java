package com.urntt.serverlist.gametest.mixin;

import com.mojang.blaze3d.platform.Window;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Moves the game's window to the background and back, which the test framework pretends is always focused.
 */
@Mixin(Window.class)
public interface WindowAccessor {
	@Accessor("focused")
	void serverlistGametest$setFocused(boolean focused);
}
