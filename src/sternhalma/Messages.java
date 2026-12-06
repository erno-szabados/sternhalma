package sternhalma;

import java.text.MessageFormat;
import java.util.Locale;
import java.util.MissingResourceException;
import java.util.ResourceBundle;

/**
 * Access to the user-interface strings. The active locale is set at startup
 * from the saved preference (see {@link Main}) and can be changed from the
 * Language menu. The bundles live next to this class: messages.properties
 * (English, the fallback) and its locale variants.
 */
public final class Messages {

    private static final String BUNDLE = "sternhalma.messages";

    private static volatile Locale locale = Locale.ENGLISH;

    private Messages() {
    }

    public static void setLocale(Locale newLocale) {
        locale = newLocale;
    }

    public static Locale getLocale() {
        return locale;
    }

    /**
     * The string for {@code key} in the active locale, with {@code args}
     * interpolated into its {0}, {1}, ... placeholders. Unknown keys render
     * as the key itself rather than crashing the UI.
     */
    public static String get(String key, Object... args) {
        String pattern;
        try {
            pattern = ResourceBundle.getBundle(BUNDLE, locale).getString(key);
        } catch (MissingResourceException e) {
            return key;
        }
        return args.length == 0 ? pattern : MessageFormat.format(pattern, args);
    }
}