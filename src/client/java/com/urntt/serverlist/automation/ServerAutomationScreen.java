package com.urntt.serverlist.automation;

import com.urntt.serverlist.ServerListClient;
import com.urntt.serverlist.config.SettingKeys;
import com.urntt.serverlist.ui.WidgetRowList;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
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

	/** Enough for any lobby, and a bound for what a servers.dat entry can grow to. */
	private static final int MAX_ACTIONS = 20;
	private static final int GAP = 4;
	private static final int LINE = Button.DEFAULT_HEIGHT;
	private static final int SMALL_BUTTON_WIDTH = 20;
	private static final int DELAY_WIDTH = 102;
	private static final int TYPE_WIDTH = WidgetRowList.CONTENT_WIDTH - 3 * (SMALL_BUTTON_WIDTH + GAP);
	private static final int VALUE_WIDTH = WidgetRowList.CONTENT_WIDTH - DELAY_WIDTH - GAP;
	/** An action takes two lines of widgets, with a wider gap to the next action. */
	private static final int ACTION_ROW_HEIGHT = 2 * LINE + 3 * GAP;
	private static final int VALID_COLOR = EditBox.DEFAULT_TEXT_COLOR;
	private static final int INVALID_COLOR = 0xFFFF5555;

	private final Screen lastScreen;
	private final ServerData server;
	private final HeaderAndFooterLayout layout = new HeaderAndFooterLayout(this);
	private final List<ActionDraft> drafts = new ArrayList<>();
	private ReconnectOverride reconnect;
	private JoinTrigger trigger;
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

		EditBox value = new EditBox(this.font, VALUE_WIDTH, LINE, draft.type.hint());
		value.setMaxLength(JoinAction.MAX_TEXT_LENGTH);
		value.setHint(draft.type.hint().copy().withStyle(EditBox.DEFAULT_HINT_STYLE));
		value.setValue(draft.value());
		value.setResponder(text -> {
			draft.setValue(text);
			value.setTextColor(draft.isValid() ? VALID_COLOR : INVALID_COLOR);
			this.updateDoneButton();
		});
		value.setTextColor(draft.isValid() ? VALID_COLOR : INVALID_COLOR);

		AbstractWidget delay = new OptionInstance<>(
				AutomationKeys.DELAY,
				OptionInstance.cachedConstantTooltip(Component.translatable(AutomationKeys.DELAY + AutomationKeys.TOOLTIP)),
				(caption, seconds) -> Options.genericValueLabel(caption, Component.translatable(SettingKeys.SECONDS, seconds)),
				new OptionInstance.IntRange(0, JoinAction.MAX_DELAY_SECONDS),
				draft.delaySeconds,
				seconds -> draft.delaySeconds = seconds).createButton(this.minecraft.options, 0, 0, DELAY_WIDTH);

		int buttonStep = SMALL_BUTTON_WIDTH + GAP;
		int secondLine = LINE + GAP / 2;
		return new WidgetRowList.Row(ACTION_ROW_HEIGHT)
				.add(type, 0, 0)
				.add(up, TYPE_WIDTH + GAP, 0)
				.add(down, TYPE_WIDTH + GAP + buttonStep, 0)
				.add(remove, TYPE_WIDTH + GAP + 2 * buttonStep, 0)
				.add(value, 0, secondLine)
				.add(delay, VALUE_WIDTH + GAP, secondLine);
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
	 * An action being edited. The text and the slot are kept apart, so trying another type does not lose them.
	 */
	private static final class ActionDraft {
		private JoinAction.Type type = JoinAction.Type.SEND_TEXT;
		private String text = "";
		private String slot = "";
		private int delaySeconds = 1;

		private ActionDraft() {
		}

		private ActionDraft(final JoinAction action) {
			this.type = action.type();
			this.delaySeconds = action.delaySeconds();
			this.setValue(action.value());
		}

		private String value() {
			return this.type.usesSlot() ? this.slot : this.text;
		}

		private void setValue(final String value) {
			if (this.type.usesSlot()) {
				this.slot = value;
			} else {
				this.text = value;
			}
		}

		private boolean isValid() {
			return this.toAction().isValid();
		}

		private JoinAction toAction() {
			return new JoinAction(this.type, this.value(), this.delaySeconds);
		}
	}
}
