package com.urntt.serverlist.config;

import java.math.BigDecimal;
import java.util.OptionalDouble;
import java.util.regex.Pattern;

/**
 * Which numbers a setting accepts. Its slider only offers the whole numbers players usually want; every other accepted
 * number can be typed in.
 *
 * @param sliderMin lowest number of the slider
 * @param sliderMax highest number of the slider
 * @param wholeOnly whether the setting is a count, which has no decimals and is stored as an {@code int}
 * @param negative  whether negative numbers, which mean "without a limit", are accepted
 */
public record NumberRules(int sliderMin, int sliderMax, boolean wholeOnly, boolean negative) {
	/** Plain decimal notation. {@link Double#parseDouble} also reads exponents, hexadecimal numbers and "NaN". */
	private static final Pattern NUMBER = Pattern.compile("[+-]?(\\d+\\.?\\d*|\\.\\d+)");

	public boolean accepts(final double number) {
		return Double.isFinite(number)
				&& (this.negative || number >= 0)
				&& (!this.wholeOnly || number == Math.rint(number) && Math.abs(number) <= Integer.MAX_VALUE);
	}

	/** Reads a typed number; empty if the text is not a number or the setting does not accept it. */
	public OptionalDouble parse(final String text) {
		String stripped = text.strip();
		if (!NUMBER.matcher(stripped).matches()) {
			return OptionalDouble.empty();
		}
		// Adding zero turns the negative zero of "-0" into zero.
		double number = Double.parseDouble(stripped) + 0.0;
		return this.accepts(number) ? OptionalDouble.of(number) : OptionalDouble.empty();
	}

	/** Writes a number the way players type it: without an exponent and without needless zeros. */
	public static String format(final double number) {
		return new BigDecimal(Double.toString(number)).stripTrailingZeros().toPlainString();
	}
}
