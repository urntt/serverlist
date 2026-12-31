package com.urntt.serverlist.config;

import com.urntt.serverlist.ui.WidgetRowList;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * Edits the keywords that a disconnect reason must contain for automatic reconnecting. Done saves them; Cancel and
 * Escape discard the changes.
 */
public final class ReconnectKeywordsScreen extends Screen {
	private static final Component TITLE = Component.translatable(SettingKeys.RECONNECT_KEYWORDS + ".title");
	private static final Component KEYWORD = Component.translatable(SettingKeys.RECONNECT_KEYWORDS + ".keyword");
	private static final Component ADD = Component.translatable(SettingKeys.RECONNECT_KEYWORDS + ".add");
	private static final Component RESET = Component.translatable(SettingKeys.RECONNECT_KEYWORDS + ".reset");
	private static final Component REMOVE = Component.translatable(SettingKeys.RECONNECT_KEYWORDS + ".remove");

	private static final int BUTTON_SPACING = 8;
	private static final int BUTTON_ROW_SPACING = 4;
	/** Two rows of buttons, with vanilla's margins around them. */
	private static final int FOOTER_HEIGHT = HeaderAndFooterLayout.DEFAULT_HEADER_AND_FOOTER_HEIGHT + Button.DEFAULT_HEIGHT + BUTTON_ROW_SPACING;
	private static final int REMOVE_WIDTH = 20;
	private static final int REMOVE_GAP = 4;

	private final Screen lastScreen;
	private final ServerListConfig config;
	private final HeaderAndFooterLayout layout = new HeaderAndFooterLayout(
			this, HeaderAndFooterLayout.DEFAULT_HEADER_AND_FOOTER_HEIGHT, FOOTER_HEIGHT);
	private final List<String> keywords;
	private @Nullable WidgetRowList list;

	ReconnectKeywordsScreen(final Screen lastScreen, final ServerListConfig config) {
		super(TITLE);
		this.lastScreen = lastScreen;
		this.config = config;
		this.keywords = new ArrayList<>(config.reconnectKeywords());
	}

	@Override
	protected void init() {
		this.layout.addTitleHeader(this.title, this.font);
		this.list = this.layout.addToContents(new WidgetRowList(this.minecraft));

		LinearLayout footer = this.layout.addToFooter(LinearLayout.vertical().spacing(BUTTON_ROW_SPACING));
		LinearLayout listButtons = footer.addChild(LinearLayout.horizontal().spacing(BUTTON_SPACING));
		listButtons.addChild(Button.builder(ADD, button -> {
			this.keywords.add("");
			this.rebuildRows(true);
		}).build());
		listButtons.addChild(Button.builder(RESET, button -> {
			this.keywords.clear();
			this.keywords.addAll(ReconnectRules.DEFAULT_KEYWORDS);
			this.rebuildRows(false);
		}).build());
		LinearLayout closeButtons = footer.addChild(LinearLayout.horizontal().spacing(BUTTON_SPACING));
		closeButtons.addChild(Button.builder(CommonComponents.GUI_DONE, button -> {
			this.config.setReconnectKeywords(this.keywords);
			this.onClose();
		}).build());
		closeButtons.addChild(Button.builder(CommonComponents.GUI_CANCEL, button -> this.onClose()).build());

		this.layout.visitWidgets(this::addRenderableWidget);
		this.rebuildRows(false);
		this.repositionElements();
	}

	@Override
	protected void repositionElements() {
		this.layout.arrangeElements();
		if (this.list != null) {
			this.list.updateSize(this.width, this.layout);
		}
	}

	private void rebuildRows(final boolean showLast) {
		if (this.list == null) {
			return;
		}

		List<WidgetRowList.Row> rows = new ArrayList<>();
		MultiLineTextWidget explanation = new MultiLineTextWidget(
				Component.translatable(SettingKeys.RECONNECT_KEYWORDS + ".explanation").withStyle(ChatFormatting.GRAY), this.font)
				.setMaxWidth(WidgetRowList.CONTENT_WIDTH);
		rows.add(new WidgetRowList.Row(explanation.getHeight() + 2 * REMOVE_GAP).add(explanation, 0, 0));
		for (int i = 0; i < this.keywords.size(); i++) {
			rows.add(this.keywordRow(i));
		}
		this.list.setRows(rows);
		if (showLast) {
			this.list.showRow(rows.getLast());
		}
	}

	private WidgetRowList.Row keywordRow(final int index) {
		int fieldWidth = WidgetRowList.CONTENT_WIDTH - REMOVE_WIDTH - REMOVE_GAP;
		EditBox field = new EditBox(this.font, fieldWidth, Button.DEFAULT_HEIGHT, KEYWORD);
		field.setHint(KEYWORD.copy().withStyle(EditBox.DEFAULT_HINT_STYLE));
		field.setValue(this.keywords.get(index));
		field.setResponder(text -> this.keywords.set(index, text));

		Button remove = Button.builder(Component.literal("✕"), button -> {
					this.keywords.remove(index);
					this.rebuildRows(false);
				})
				.width(REMOVE_WIDTH)
				.tooltip(Tooltip.create(REMOVE))
				.createNarration(defaultNarration -> REMOVE.copy())
				.build();
		return new WidgetRowList.Row(WidgetRowList.LINE_HEIGHT).add(field, 0, 0).add(remove, fieldWidth + REMOVE_GAP, 0);
	}

	@Override
	public void onClose() {
		this.minecraft.gui.setScreen(this.lastScreen);
	}
}
