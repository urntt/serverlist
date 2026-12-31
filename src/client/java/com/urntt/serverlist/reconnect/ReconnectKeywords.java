package com.urntt.serverlist.reconnect;

import java.util.Arrays;
import java.util.IllegalFormatException;
import java.util.List;
import java.util.Locale;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.StringUtil;

/**
 * Decides whether a disconnect reason contains one of the player's keywords.
 */
public final class ReconnectKeywords {
	private ReconnectKeywords() {
	}

	/**
	 * Whether {@code reason} contains one of {@code keywords}, ignoring case, colors and line breaks. Vanilla's own
	 * messages are searched both as the player sees them and in English, so an English keyword such as "timed out" works
	 * in every game language.
	 */
	public static boolean matches(final Component reason, final List<String> keywords) {
		String shown = normalize(reason.getString());
		String english = normalize(english(reason));
		return keywords.stream()
				.map(ReconnectKeywords::normalize)
				.filter(keyword -> !keyword.isBlank())
				.anyMatch(keyword -> shown.contains(keyword) || english.contains(keyword));
	}

	private static String normalize(final String text) {
		return StringUtil.stripColor(text).replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
	}

	/** The text of {@code component} in English, as far as vanilla's language file has it. */
	private static String english(final Component component) {
		StringBuilder text = new StringBuilder();
		if (component.getContents() instanceof TranslatableContents contents) {
			String fallback = contents.getFallback() != null ? contents.getFallback() : contents.getKey();
			String pattern = Language.DEFAULT_INSTANCE.getOrDefault(contents.getKey(), fallback);
			Object[] arguments = Arrays.stream(contents.getArgs())
					.map(argument -> argument instanceof Component nested ? english(nested) : argument)
					.toArray();
			try {
				text.append(String.format(Locale.ROOT, pattern, arguments));
			} catch (IllegalFormatException e) {
				// A server can send a key with too few arguments; the pattern alone is still searchable.
				text.append(pattern);
			}
		} else {
			text.append(component.plainCopy().getString());
		}
		component.getSiblings().forEach(sibling -> text.append(english(sibling)));
		return text.toString();
	}
}
