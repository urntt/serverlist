package com.urntt.serverlist.ui;

import net.minecraft.client.gui.components.EditBox;

/**
 * How the mod's text boxes show whether their text can be used.
 */
public final class TextBoxes {
	private static final int INVALID_COLOR = 0xFFFF5555;

	private TextBoxes() {
	}

	/** Turns the text red while it is not valid. */
	public static void showValid(final EditBox box, final boolean valid) {
		box.setTextColor(valid ? EditBox.DEFAULT_TEXT_COLOR : INVALID_COLOR);
	}
}
