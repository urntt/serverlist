package com.urntt.serverlist.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.platform.InputConstants;
import com.urntt.serverlist.automation.ServerAutomationScreen;
import com.urntt.serverlist.automation.SimulatedInput;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Lets the keys and mouse buttons that the join actions press work while the game's window is in the background, and
 * lets the player choose any key for them.
 */
@Mixin(Minecraft.class)
abstract class MinecraftMixin {
	@WrapOperation(
			method = "pauseIfInactive",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;pauseGame(Z)V"))
	private void serverlist$pauseInBackground(final Minecraft minecraft, final boolean suppressPauseMenu, final Operation<Void> original) {
		SimulatedInput.pauseInBackground(minecraft, () -> original.call(minecraft, suppressPauseMenu));
	}

	/** Vanilla only mines on while the cursor is grabbed, which it cannot be in the background. */
	@ModifyExpressionValue(
			method = "handleKeybinds",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/MouseHandler;isMouseGrabbed()Z"))
	private boolean serverlist$mineInBackground(final boolean mouseGrabbed) {
		return mouseGrabbed || SimulatedInput.isAnyPressed();
	}

	/** The keys for fullscreen and screenshots act before the open screen gets to see them. */
	@Inject(method = "handleGlobalKeyPress", at = @At("HEAD"), cancellable = true)
	private void serverlist$recordGlobalKey(final InputConstants.Key key, final boolean controlDown, final CallbackInfoReturnable<Boolean> cir) {
		if (((Minecraft) (Object) this).gui.screen() instanceof ServerAutomationScreen screen && screen.isRecording()) {
			cir.setReturnValue(false);
		}
	}
}
