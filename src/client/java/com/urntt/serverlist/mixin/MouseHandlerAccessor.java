package com.urntt.serverlist.mixin;

import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Presses mouse buttons for the join actions.
 */
@Mixin(MouseHandler.class)
public interface MouseHandlerAccessor {
	@Invoker("onButton")
	void serverlist$onButton(long window, MouseButtonInfo button, int action);

	@Accessor("activeButton")
	@Nullable MouseButtonInfo serverlist$activeButton();

	@Accessor("activeButton")
	void serverlist$setActiveButton(@Nullable MouseButtonInfo button);
}
