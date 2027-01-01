package com.urntt.serverlist.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import com.urntt.serverlist.automation.SimulatedInput;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Tells the join actions when the player presses a key that one of them holds.
 */
@Mixin(KeyboardHandler.class)
abstract class KeyboardHandlerMixin {
	@Shadow
	@Final
	private Minecraft minecraft;

	@Inject(method = "keyPress", at = @At("HEAD"))
	private void serverlist$keyPress(final long window, final int action, final KeyEvent event, final CallbackInfo ci) {
		if (action == InputConstants.PRESS) {
			SimulatedInput.onPress(this.minecraft, InputConstants.getKey(event));
		}
	}
}
