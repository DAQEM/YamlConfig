package com.daqem.yamlconfig.api.config.entry;

import net.minecraft.network.chat.Component;

/**
 * Optional interface for enums used in config entries, supplying the name shown in the config screen.
 * An entry-specific translation key still takes precedence, see {@link #translationKey(String, Enum)}.
 */
public interface IConfigEnum {

    /** The name shown for this constant when no entry-specific translation exists. */
    Component getDisplayName();

    /**
     * The entry-specific translation key for a constant: {@code yamlconfig.<mod>.<config>.<path>.<constant>},
     * with the constant name in lower case. For example {@code yamlconfig.questlines.client.tracker.anchor.top_left}.
     *
     * @param entryTranslationKey the entry's key without the {@code yamlconfig.} prefix, as passed to config screen components
     */
    static String translationKey(String entryTranslationKey, Enum<?> value) {
        return "yamlconfig." + entryTranslationKey + "." + value.name().toLowerCase(java.util.Locale.ROOT);
    }

    /** A readable fallback for a constant name: {@code TOP_LEFT} and {@code topLeft} become {@code Top Left}. */
    static String readableName(String name) {
        StringBuilder out = new StringBuilder(name.length() + 4);
        boolean wordStart = true;
        char previous = 0;
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (c == '_' || c == '-' || c == ' ') {
                wordStart = true;
            } else {
                boolean newWord = wordStart || (Character.isUpperCase(c) && Character.isLowerCase(previous));
                if (newWord && !out.isEmpty()) out.append(' ');
                out.append(newWord ? Character.toUpperCase(c) : Character.toLowerCase(c));
                wordStart = false;
            }
            previous = c;
        }
        return out.toString();
    }
}
