package com.urntt.serverlist.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import com.urntt.serverlist.automation.SimulatedInput;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Tells the join actions when the player presses a mouse button that one of them holds.
 */
@Mixin(MouseHandler.class)
abstract class MouseHandlerMixin {
	@Shadow
	@Final
	private Minecraft minecraft;

	@Inject(method = "onButton", at = @At("HEAD"))
	private void serverlist$onButton(final long window, final MouseButtonInfo button, final int action, final CallbackInfo ci) {
		if (action == InputConstants.PRESS) {
			SimulatedInput.onPress(this.minecraft, InputConstants.Type.MOUSE.getOrCreate(button.button()));
		}
	}
}
