package com.urntt.serverlist.automation;

/**
 * Translation keys of the per-server settings and the join actions.
 */
final class AutomationKeys {
	private static final String PREFIX = "serverlist.automation.";

	static final String OPEN = PREFIX + "open";
	static final String TITLE = PREFIX + "title";
	static final String RECONNECT = PREFIX + "reconnect";
	static final String JOIN_ACTIONS_OFF = PREFIX + "joinActionsOff";
	static final String TRIGGER = PREFIX + "trigger";
	static final String ACTION = PREFIX + "action";
	static final String TEXT_HINT = ACTION + ".textHint";
	static final String SLOT_HINT = ACTION + ".slotHint";
	static final String KEY_HINT = ACTION + ".keyHint";
	static final String RECORDING = ACTION + ".recording";
	static final String CLICK = ACTION + ".click";
	static final String HOLD = ACTION + ".hold";
	static final String DELAY = ACTION + ".delay";
	static final String MOVE_UP = ACTION + ".moveUp";
	static final String MOVE_DOWN = ACTION + ".moveDown";
	static final String REMOVE = ACTION + ".remove";
	static final String ADD = ACTION + ".add";
	static final String PLAIN_TEXT = PREFIX + "plainText";
	static final String TIMED_OUT = PREFIX + "timedOut";

	/** Suffix of the key that describes an option, shown as its tooltip. */
	static final String TOOLTIP = ".tooltip";

	private AutomationKeys() {
	}
}
