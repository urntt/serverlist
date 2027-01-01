package com.urntt.serverlist.automation;

import com.mojang.blaze3d.platform.InputConstants;
import com.urntt.serverlist.ServerListClient;
import com.urntt.serverlist.config.NumberRules;
import com.urntt.serverlist.config.Seconds;
import com.urntt.serverlist.config.SettingKeys;
import com.urntt.serverlist.ui.NumberInput;
import com.urntt.serverlist.ui.TextBoxes;
import com.urntt.serverlist.ui.WidgetRowList;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * Edits the automatic reconnecting choice and the join actions of one server.
 *
 * <p>Done writes them to the {@link ServerData} the Add/Edit Server screen works on, which that screen's own Done saves
 * and its Cancel discards. Cancel and Escape discard the changes made here.
 */
public final class ServerAutomationScreen extends Screen {
	public static final Component TITLE = Component.translatable(AutomationKeys.TITLE);
	public static final Component ADD = Component.translatable(AutomationKeys.ADD);
	private static final Component MOVE_UP = Component.translatable(AutomationKeys.MOVE_UP);
	private static final Component MOVE_DOWN = Component.translatable(AutomationKeys.MOVE_DOWN);
	private static final Component REMOVE = Component.translatable(AutomationKeys.REMOVE);
	/** Styled like vanilla's Controls screen while it waits for a key. */
	private static final Component RECORDING = Component.literal("> ")
			.append(Component.translatable(AutomationKeys.RECORDING).withStyle(ChatFormatting.WHITE, ChatFormatting.UNDERLINE))
			.append(" <")
			.withStyle(ChatFormatting.YELLOW);

	/** Enough for any lobby, and a bound for what a servers.dat entry can grow to. */
	private static final int MAX_ACTIONS = 20;
	private static final int GAP = 4;
	private static final int LINE = Button.DEFAULT_HEIGHT;
	private static final int SMALL_BUTTON_WIDTH = 20;
	/** Width of a widget that shares its line with another one. */
	private static final int HALF_WIDTH = (WidgetRowList.CONTENT_WIDTH - GAP) / 2;
	private static final int TYPE_WIDTH = WidgetRowList.CONTENT_WIDTH - 3 * (SMALL_BUTTON_WIDTH + GAP);
	/** Distance between the lines of an action. */
	private static final int LINE_STEP = LINE + GAP / 2;
	/** An action takes three lines of widgets, with a wider gap to the next action. */
	private static final int ACTION_ROW_HEIGHT = 2 * LINE_STEP + LINE + 2 * GAP;

	private final Screen lastScreen;
	private final ServerData server;
	private final HeaderAndFooterLayout layout = new HeaderAndFooterLayout(this);
	private final List<ActionDraft> drafts = new ArrayList<>();
	private ReconnectOverride reconnect;
	private JoinTrigger trigger;
	/** The action whose keys the player is choosing now. */
	private @Nullable ActionDraft recording;
	/** The Shift, Ctrl or Alt key pressed last while recording. Releasing it before pressing another key chooses it. */
	private InputConstants.@Nullable Key pressedModifier;
	private @Nullable WidgetRowList list;
	private @Nullable Button doneButton;

	public ServerAutomationScreen(final Screen lastScreen, final ServerData server) {
		super(TITLE);
		this.lastScreen = lastScreen;
		this.server = server;
		ServerAutomation automation = ServerAutomation.of(server);
		this.reconnect = automation.reconnect();
		this.trigger = automation.trigger();
		automation.actions().forEach(action -> this.drafts.add(new ActionDraft(action)));
	}

	@Override
	protected void init() {
		this.layout.addTitleHeader(this.title, this.font);
		this.list = this.layout.addToContents(new WidgetRowList(this.minecraft));
		LinearLayout footer = this.layout.addToFooter(LinearLayout.horizontal().spacing(8));
		this.doneButton = footer.addChild(Button.builder(CommonComponents.GUI_DONE, button -> this.saveAndClose()).build());
		footer.addChild(Button.builder(CommonComponents.GUI_CANCEL, button -> this.onClose()).build());
		this.layout.visitWidgets(this::addRenderableWidget);
		this.rebuildRows(null);
		this.repositionElements();
	}

	@Override
	protected void repositionElements() {
		this.layout.arrangeElements();
		if (this.list != null) {
			this.list.updateSize(this.width, this.layout);
		}
	}

	/**
	 * Shows the current drafts.
	 *
	 * @param visible a draft to scroll to
	 */
	private void rebuildRows(final @Nullable ActionDraft visible) {
		if (this.list == null) {
			return;
		}

		boolean globalReconnect = ServerListClient.settings().autoReconnect();
		List<WidgetRowList.Row> rows = new ArrayList<>();
		rows.add(line(CycleButton.builder(value -> value.label(globalReconnect), this.reconnect)
				.withValues(ReconnectOverride.values())
				.withTooltip(value -> Tooltip.create(Component.translatable(AutomationKeys.RECONNECT + AutomationKeys.TOOLTIP)))
				.create(Component.translatable(AutomationKeys.RECONNECT), (button, value) -> this.reconnect = value)));
		rows.add(line(CycleButton.builder(JoinTrigger::label, this.trigger)
				.withValues(JoinTrigger.values())
				.withTooltip(value -> Tooltip.create(value.description()))
				.create(Component.translatable(AutomationKeys.TRIGGER), (button, value) -> this.trigger = value)));

		WidgetRowList.Row visibleRow = null;
		for (int i = 0; i < this.drafts.size(); i++) {
			WidgetRowList.Row row = this.actionRow(i);
			rows.add(row);
			if (this.drafts.get(i) == visible) {
				visibleRow = row;
			}
		}

		Button add = Button.builder(ADD, button -> {
			ActionDraft draft = new ActionDraft();
			this.drafts.add(draft);
			this.rebuildRows(draft);
		}).build();
		add.active = this.drafts.size() < MAX_ACTIONS;
		rows.add(line(add));
		rows.add(note(Component.translatable(AutomationKeys.PLAIN_TEXT)));
		if (!ServerListClient.settings().joinActions()) {
			rows.add(note(Component.translatable(AutomationKeys.JOIN_ACTIONS_OFF)));
		}

		this.list.setRows(rows);
		if (visibleRow != null) {
			this.list.showRow(visibleRow);
		}
		this.updateDoneButton();
	}

	private static WidgetRowList.Row line(final AbstractWidget widget) {
		widget.setWidth(WidgetRowList.CONTENT_WIDTH);
		return new WidgetRowList.Row(WidgetRowList.LINE_HEIGHT).add(widget, 0, 0);
	}

	private WidgetRowList.Row note(final Component text) {
		MultiLineTextWidget widget = new MultiLineTextWidget(text.copy().withStyle(ChatFormatting.GRAY), this.font)
				.setMaxWidth(WidgetRowList.CONTENT_WIDTH);
		return new WidgetRowList.Row(widget.getHeight() + 2 * GAP).add(widget, 0, GAP);
	}

	private WidgetRowList.Row actionRow(final int index) {
		ActionDraft draft = this.drafts.get(index);
		CycleButton<JoinAction.Type> type = CycleButton.builder(JoinAction.Type::label, draft.type)
				.withValues(JoinAction.Type.values())
				.withTooltip(value -> Tooltip.create(value.description()))
				.create(0, 0, TYPE_WIDTH, LINE, Component.translatable(AutomationKeys.ACTION, index + 1), (button, value) -> {
					draft.type = value;
					this.rebuildRows(draft);
				});

		Button up = smallButton("▲", MOVE_UP, () -> this.moveAction(index, index - 1));
		up.active = index > 0;
		Button down = smallButton("▼", MOVE_DOWN, () -> this.moveAction(index, index + 1));
		down.active = index < this.drafts.size() - 1;
		Button remove = smallButton("✕", REMOVE, () -> {
			this.drafts.remove(index);
			this.rebuildRows(null);
		});

		int buttonStep = SMALL_BUTTON_WIDTH + GAP;
		WidgetRowList.Row row = new WidgetRowList.Row(ACTION_ROW_HEIGHT)
				.add(type, 0, 0)
				.add(up, TYPE_WIDTH + GAP, 0)
				.add(down, TYPE_WIDTH + GAP + buttonStep, 0)
				.add(remove, TYPE_WIDTH + GAP + 2 * buttonStep, 0);
		switch (draft.type) {
			case SEND_TEXT, USE_HOTBAR_ITEM -> row
					.add(this.valueBox(draft, WidgetRowList.CONTENT_WIDTH), 0, LINE_STEP)
					.add(this.delay(draft, WidgetRowList.CONTENT_WIDTH, NumberInput.WIDE_BOX), 0, 2 * LINE_STEP);
			case CLICK_MENU_SLOT -> row
					.add(this.valueBox(draft, HALF_WIDTH), 0, LINE_STEP)
					.add(CycleButton.builder(SlotClick::label, draft.click)
							.withValues(SlotClick.values())
							.withTooltip(value -> Tooltip.create(Component.translatable(AutomationKeys.CLICK + AutomationKeys.TOOLTIP)))
							.displayOnlyValue()
							.create(0, 0, HALF_WIDTH, LINE, Component.translatable(AutomationKeys.CLICK), (button, value) -> draft.click = value),
							HALF_WIDTH + GAP, LINE_STEP)
					.add(this.delay(draft, WidgetRowList.CONTENT_WIDTH, NumberInput.WIDE_BOX), 0, 2 * LINE_STEP);
			case PRESS_INPUT -> row
					.add(this.recordButton(draft), 0, LINE_STEP)
					.add(new NumberInput(this.font, HALF_WIDTH, NumberInput.NARROW_BOX,
							Component.translatable(AutomationKeys.HOLD), Component.translatable(AutomationKeys.HOLD + AutomationKeys.TOOLTIP),
							JoinAction.HOLD_SECONDS, ServerAutomationScreen::holdLabel, draft.hold, changed -> {
								draft.hold = changed.text();
								this.updateDoneButton();
							}), 0, 2 * LINE_STEP)
					.add(this.delay(draft, HALF_WIDTH, NumberInput.NARROW_BOX), HALF_WIDTH + GAP, 2 * LINE_STEP);
		}
		return row;
	}

	private EditBox valueBox(final ActionDraft draft, final int width) {
		EditBox box = new EditBox(this.font, width, LINE, draft.type.hint());
		box.setMaxLength(JoinAction.MAX_TEXT_LENGTH);
		box.setHint(draft.type.hint().copy().withStyle(EditBox.DEFAULT_HINT_STYLE));
		box.setValue(draft.value());
		box.setResponder(text -> {
			draft.setValue(text);
			TextBoxes.showValid(box, draft.isValueValid());
			this.updateDoneButton();
		});
		TextBoxes.showValid(box, draft.isValueValid());
		return box;
	}

	private NumberInput delay(final ActionDraft draft, final int width, final int boxWidth) {
		return new NumberInput(this.font, width, boxWidth,
				Component.translatable(AutomationKeys.DELAY), Component.translatable(AutomationKeys.DELAY + AutomationKeys.TOOLTIP),
				JoinAction.DELAY_SECONDS, Seconds::label, draft.delay, changed -> {
					draft.delay = changed.text();
					this.updateDoneButton();
				});
	}

	private static Component holdLabel(final double seconds) {
		return seconds < 0 ? Component.translatable(SettingKeys.UNLIMITED) : Seconds.label(seconds);
	}

	/** Shows the keys of an action and, once clicked, takes the next key or mouse button the player presses. */
	private Button recordButton(final ActionDraft draft) {
		Component keys = InputCombo.parse(draft.input).map(InputCombo::label).orElseGet(draft.type::hint);
		return Button.builder(draft == this.recording ? RECORDING : keys, button -> {
			this.recording = draft;
			this.pressedModifier = null;
			button.setMessage(RECORDING);
		}).width(WidgetRowList.CONTENT_WIDTH).tooltip(Tooltip.create(Component.translatable(AutomationKeys.KEY_HINT + AutomationKeys.TOOLTIP))).build();
	}

	/** Whether the next key or mouse button is meant for an action and not for the screen or the game. */
	public boolean isRecording() {
		return this.recording != null;
	}

	private void record(final InputConstants.Key key, final int modifiers) {
		ActionDraft draft = this.recording;
		this.recording = null;
		if (draft != null) {
			draft.input = InputCombo.pressed(key, modifiers).serialize();
			this.rebuildRows(draft);
		}
	}

	@Override
	public boolean keyPressed(final KeyEvent event) {
		if (!this.isRecording()) {
			return super.keyPressed(event);
		}
		InputConstants.Key key = InputConstants.getKey(event);
		if (InputCombo.isModifier(key)) {
			this.pressedModifier = key;
		} else if (!event.repeat() && !key.equals(InputConstants.UNKNOWN)) {
			// The key that started recording repeats while it is still down.
			this.record(key, event.modifiers());
		}
		return true;
	}

	@Override
	public boolean keyReleased(final KeyEvent event) {
		if (!this.isRecording()) {
			return super.keyReleased(event);
		}
		InputConstants.Key key = InputConstants.getKey(event);
		if (key.equals(this.pressedModifier)) {
			this.record(key, event.modifiers());
		}
		return true;
	}

	@Override
	public boolean mouseClicked(final MouseButtonEvent event, final boolean doubleClick) {
		if (!this.isRecording()) {
			return super.mouseClicked(event, doubleClick);
		}
		this.record(InputConstants.Type.MOUSE.getOrCreate(event.button()), event.modifiers());
		return true;
	}

	/** A button that shows a symbol and explains itself in its tooltip and to the narrator. */
	private static Button smallButton(final String symbol, final Component description, final Runnable action) {
		return Button.builder(Component.literal(symbol), button -> action.run())
				.width(SMALL_BUTTON_WIDTH)
				.tooltip(Tooltip.create(description))
				.createNarration(defaultNarration -> description.copy())
				.build();
	}

	private void moveAction(final int from, final int to) {
		Collections.swap(this.drafts, from, to);
		this.rebuildRows(this.drafts.get(to));
	}

	private void updateDoneButton() {
		if (this.doneButton != null) {
			this.doneButton.active = this.drafts.stream().allMatch(ActionDraft::isValid);
		}
	}

	private void saveAndClose() {
		new ServerAutomation(this.reconnect, this.trigger, this.drafts.stream().map(ActionDraft::toAction).toList()).applyTo(this.server);
		this.onClose();
	}

	@Override
	public void onClose() {
		this.minecraft.gui.setScreen(this.lastScreen);
	}

	/**
	 * An action being edited. The text, the slot and the keys are kept apart, so trying another type does not lose them.
	 * The times are kept as typed, because they need not be valid numbers yet.
	 */
	private static final class ActionDraft {
		private JoinAction.Type type = JoinAction.Type.SEND_TEXT;
		private String text = "";
		private String slot = "";
		private SlotClick click = SlotClick.LEFT;
		private String input = "";
		private String hold = "0";
		private String delay = "1";

		private ActionDraft() {
		}

		private ActionDraft(final JoinAction action) {
			this.type = action.type();
			this.click = action.click();
			this.hold = NumberRules.format(action.holdSeconds());
			this.delay = NumberRules.format(action.delaySeconds());
			this.setValue(action.value());
		}

		private String value() {
			return switch (this.type) {
				case SEND_TEXT -> this.text;
				case USE_HOTBAR_ITEM, CLICK_MENU_SLOT -> this.slot;
				case PRESS_INPUT -> this.input;
			};
		}

		private void setValue(final String value) {
			switch (this.type) {
				case SEND_TEXT -> this.text = value;
				case USE_HOTBAR_ITEM, CLICK_MENU_SLOT -> this.slot = value;
				case PRESS_INPUT -> this.input = value;
			}
		}

		private boolean isValueValid() {
			return this.type.accepts(this.value().strip());
		}

		private boolean isValid() {
			return this.toAction().isValid();
		}

		private JoinAction toAction() {
			return new JoinAction(this.type, this.value(), JoinAction.DELAY_SECONDS.parse(this.delay).orElse(Double.NaN),
					JoinAction.HOLD_SECONDS.parse(this.hold).orElse(Double.NaN), this.click);
		}
	}
}
