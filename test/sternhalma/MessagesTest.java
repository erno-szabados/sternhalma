package sternhalma;

import static org.junit.Assert.assertEquals;

import java.util.HashSet;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.Set;

import org.junit.Test;

public class MessagesTest {

    @Test
    public void allLocalesHaveTheSameKeys() {
        ResourceBundle english = ResourceBundle.getBundle(
            "sternhalma.messages", Locale.ENGLISH);
        Set<String> expected = keys(english);
        for (Locale locale : new Locale[] {Locale.forLanguageTag("hu"),
                Locale.GERMAN}) {
            ResourceBundle bundle = ResourceBundle.getBundle(
                "sternhalma.messages", locale);
            assertEquals("key set differs for " + locale, expected,
                keys(bundle));
        }
    }

    /** ResourceBundle.getKeys() is an Enumeration on Java 8. */
    private static Set<String> keys(ResourceBundle bundle) {
        Set<String> keys = new HashSet<String>();
        for (java.util.Enumeration<String> e = bundle.getKeys();
                e.hasMoreElements();) {
            keys.add(e.nextElement());
        }
        return keys;
    }

    @Test
    public void argumentsAreInterpolated() {
        Locale previous = Messages.getLocale();
        try {
            Messages.setLocale(Locale.forLanguageTag("hu"));
            assertEquals("K\u00E9k k\u00F6vetkezik",
                Messages.get("status.toMove", "K\u00E9k"));
            assertEquals("Piros (sz\u00E1m\u00EDt\u00F3g\u00E9p, 2. szint) "
                + "gondolkodik...",
                Messages.get("status.thinking", "Piros", 2));
        } finally {
            Messages.setLocale(previous);
        }
    }

    @Test
    public void englishIsTheDefaultLocale() {
        assertEquals(Locale.ENGLISH, Messages.getLocale());
    }
}