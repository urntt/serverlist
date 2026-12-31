package com.urntt.serverlist.ui;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;

/**
 * A scrolling list whose rows hold vanilla widgets at fixed offsets, for screens on which the player adds, moves and
 * removes rows.
 */
public final class WidgetRowList extends ContainerObjectSelectionList<WidgetRowList.Row> {
	/** Width available to the widgets of a row, a little less than vanilla's option lists use. */
	public static final int CONTENT_WIDTH = 306;
	/** Height of a row that holds one line of vanilla widgets, as in vanilla's option lists. */
	public static final int LINE_HEIGHT = 25;

	public WidgetRowList(final Minecraft minecraft) {
		super(minecraft, 0, 0, 0, LINE_HEIGHT);
	}

	@Override
	public int getRowWidth() {
		return CONTENT_WIDTH + 2 * Entry.CONTENT_PADDING;
	}

	/** Replaces all rows and keeps the scroll position as far as the new rows allow. */
	public void setRows(final List<Row> rows) {
		this.setFocused(null);
		this.clearEntries();
		for (Row row : rows) {
			this.addEntry(row, row.rowHeight);
		}
		this.refreshScrollAmount();
	}

	/** Scrolls until {@code row} is fully visible. */
	public void showRow(final Row row) {
		this.scrollToEntry(row);
	}

	public static final class Row extends ContainerObjectSelectionList.Entry<Row> {
		private final int rowHeight;
		private final List<AbstractWidget> widgets = new ArrayList<>();
		private final List<int[]> offsets = new ArrayList<>();

		public Row(final int rowHeight) {
			this.rowHeight = rowHeight;
		}

		/** Adds {@code widget} at an offset from the row's top left corner. */
		public Row add(final AbstractWidget widget, final int x, final int y) {
			this.widgets.add(widget);
			this.offsets.add(new int[] {x, y});
			return this;
		}

		@Override
		public void extractContent(final GuiGraphicsExtractor graphics, final boolean hovered) {
			for (int i = 0; i < this.widgets.size(); i++) {
				int[] offset = this.offsets.get(i);
				AbstractWidget widget = this.widgets.get(i);
				widget.setPosition(this.getContentX() + offset[0], this.getContentY() + offset[1]);
				widget.extractRenderState(graphics);
			}
		}

		@Override
		public List<? extends GuiEventListener> children() {
			return this.widgets;
		}

		@Override
		public List<? extends NarratableEntry> narratables() {
			return this.widgets;
		}
	}
}
