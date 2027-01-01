package com.urntt.serverlist.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.platform.InputConstants;
import com.urntt.serverlist.automation.SimulatedInput;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Vanilla asks the keyboard itself for some keys, for example whether Ctrl is down when dropping an item. This makes the
 * keys that the join actions press count there.
 */
@Mixin(InputConstants.class)
abstract class InputConstantsMixin {
	@WrapMethod(method = "isKeyDown")
	private static boolean serverlist$isKeyDown(final int key, final Operation<Boolean> original) {
		return SimulatedInput.isKeyPressed(key) || original.call(key);
	}
}
