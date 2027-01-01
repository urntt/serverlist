package com.urntt.serverlist.ui;

import com.urntt.serverlist.config.NumberRules;
import java.util.List;
import java.util.OptionalDouble;
import java.util.function.Consumer;
import java.util.function.DoubleFunction;
import net.minecraft.client.Options;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractContainerWidget;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * A number setting: a slider for the usual numbers, and a text box to its right for any number its {@link NumberRules}
 * accept. While the number is outside of the slider's range, the slider's knob stays at the end and its label shows the
 * number. Text that is not accepted turns red, and the number from before the player started typing applies again.
 */
public final class NumberInput extends AbstractContainerWidget {
	/** Width of the text box where a row holds only one number; fits every whole number a setting accepts. */
	public static final int WIDE_BOX = 70;
	/** Width of the text box where a row holds two numbers. */
	public static final int NARROW_BOX = 44;
	/** Enough for every number in plain notation, so that none is cut off. */
	private static final int MAX_LENGTH = 400;
	private static final int GAP = 4;
	private static final int HEIGHT = AbstractSliderButton.DEFAULT_HEIGHT;

	private final NumberRules rules;
	private final DoubleFunction<Component> label;
	private final Consumer<NumberInput> responder;
	private final NumberSlider slider;
	private final EditBox box;
	/** The number that applies; empty if there has not been a valid one yet. */
	private OptionalDouble number;
	private OptionalDouble numberBeforeTyping;
	private @Nullable GuiEventListener lastFocused;

	/**
	 * @param label     how the slider shows a number, after the caption
	 * @param text      the number as typed, which need not be valid
	 * @param responder called whenever the text changes, by typing or with the slider
	 */
	public NumberInput(
			final Font font, final int width, final int boxWidth, final Component caption, final Component description,
			final NumberRules rules, final DoubleFunction<Component> label, final String text, final Consumer<NumberInput> responder) {
		super(0, 0, width, HEIGHT, caption);
		this.rules = rules;
		this.label = label;
		this.responder = responder;
		this.number = rules.parse(text);
		this.numberBeforeTyping = this.number;

		Tooltip tooltip = Tooltip.create(description);
		this.slider = new NumberSlider(width - boxWidth - GAP);
		this.slider.setTooltip(tooltip);
		this.box = new NumberBox(font, boxWidth);
		this.box.setTooltip(tooltip);
		this.box.setMaxLength(MAX_LENGTH);
		this.box.setValue(text);
		this.box.setResponder(ignored -> this.textChanged());
		this.showNumber();
	}

	/** The text as typed. */
	public String text() {
		return this.box.getValue();
	}

	/** The number that applies: the typed one, or the one from before typing while the text is not accepted. */
	public OptionalDouble number() {
		return this.number;
	}

	/** Greys both widgets out, or makes them usable again. */
	public void setEditable(final boolean editable) {
		this.active = editable;
		this.slider.active = editable;
		this.box.active = editable;
		this.box.setEditable(editable);
	}

	private void textChanged() {
		OptionalDouble typed = this.rules.parse(this.text());
		this.number = typed.isPresent() ? typed : this.numberBeforeTyping;
		this.showNumber();
		this.responder.accept(this);
	}

	private void showNumber() {
		TextBoxes.showValid(this.box, this.rules.parse(this.text()).isPresent());
		this.number.ifPresent(this.slider::moveTo);
		this.slider.updateMessage();
	}

	@Override
	public List<? extends AbstractWidget> children() {
		return List.of(this.slider, this.box);
	}

	@Override
	public void setX(final int x) {
		super.setX(x);
		this.slider.setX(x);
		this.box.setX(x + this.slider.getWidth() + GAP);
	}

	@Override
	public void setY(final int y) {
		super.setY(y);
		this.slider.setY(y);
		this.box.setY(y);
	}

	/**
	 * Vanilla's lists take the focus away and give it back when a row's widget is clicked again. A container forgets which
	 * of its widgets had the focus then, so the text box would stop taking input after the second click.
	 */
	@Override
	public void setFocused(final boolean focused) {
		if (!focused) {
			this.lastFocused = this.getFocused();
		} else if (this.getFocused() == null && this.lastFocused != null) {
			this.setFocused(this.lastFocused);
		}
		super.setFocused(focused);
	}

	@Override
	protected int contentHeight() {
		return this.height;
	}

	@Override
	protected void extractWidgetRenderState(final GuiGraphicsExtractor graphics) {
		this.slider.extractRenderState(graphics);
		this.box.extractRenderState(graphics);
	}

	@Override
	protected void updateWidgetNarration(final NarrationElementOutput output) {
		AbstractWidget hovered = this.slider.isHovered() ? this.slider : this.box.isHovered() ? this.box : null;
		AbstractWidget focused = this.slider.isFocused() ? this.slider : this.box.isFocused() ? this.box : null;
		AbstractWidget narrated = getNarratedChild(output.narrationTrigger(), hovered, focused);
		if (narrated != null) {
			narrated.updateNarration(output);
		}
	}

	private final class NumberBox extends EditBox {
		private NumberBox(final Font font, final int width) {
			super(font, width, HEIGHT, NumberInput.this.getMessage());
		}

		@Override
		public void setFocused(final boolean focused) {
			if (focused && !this.isFocused()) {
				NumberInput.this.numberBeforeTyping = NumberInput.this.number;
			}
			super.setFocused(focused);
		}
	}

	private final class NumberSlider extends AbstractSliderButton {
		private NumberSlider(final int width) {
			super(0, 0, width, HEIGHT, NumberInput.this.getMessage(), 0.0);
		}

		/** Moves the knob to {@code number}, or to the end that is closer to it. */
		private void moveTo(final double number) {
			NumberRules rules = NumberInput.this.rules;
			this.value = Math.clamp((number - rules.sliderMin()) / (rules.sliderMax() - rules.sliderMin()), 0.0, 1.0);
		}

		/** The player moved the knob to {@code position}, from 0 to 1. Typing the number has the same effect. */
		@Override
		protected void setValue(final double position) {
			NumberRules rules = NumberInput.this.rules;
			this.pick(rules.sliderMin() + Math.round(Math.clamp(position, 0.0, 1.0) * (rules.sliderMax() - rules.sliderMin())));
		}

		private void pick(final long number) {
			String text = NumberRules.format(number);
			if (!NumberInput.this.text().equals(text)) {
				NumberInput.this.box.setValue(text);
			}
		}

		/** The arrow keys go to the next whole number instead of moving the knob by one pixel. */
		@Override
		public boolean keyPressed(final KeyEvent event) {
			if (!this.canChangeValue || !event.isLeft() && !event.isRight()) {
				return super.keyPressed(event);
			}
			NumberRules rules = NumberInput.this.rules;
			double number = NumberInput.this.number.orElse(rules.sliderMin());
			double next = event.isLeft() ? Math.ceil(number) - 1 : Math.floor(number) + 1;
			if (event.isLeft() ? number > rules.sliderMin() : number < rules.sliderMax()) {
				this.pick((long) Math.clamp(next, rules.sliderMin(), rules.sliderMax()));
			}
			return true;
		}

		/** Shows the caption alone as long as there is no number. */
		@Override
		protected void updateMessage() {
			Component caption = NumberInput.this.getMessage();
			OptionalDouble number = NumberInput.this.number;
			this.setMessage(number.isPresent() ? Options.genericValueLabel(caption, NumberInput.this.label.apply(number.getAsDouble())) : caption);
		}

		/** {@link #setValue} applies the number itself. */
		@Override
		protected void applyValue() {
		}
	}
}
