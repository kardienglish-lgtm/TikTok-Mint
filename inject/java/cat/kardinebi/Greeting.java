package cat.kardinebi;

/**
 * The line TikTok shows when it restarts: "С возвращением!" over the feed.
 *
 * The text is not in the apk; it arrives while the screen is up, so it is
 * changed where every TextView already passes through: Badge.setText.
 * Only the exact title is replaced, nothing else on the screen.
 */
public final class Greeting {

    private Greeting() {}

    static final String FROM = "С возвращением!";
    static final String TO = "Привет!";

    /** The line under it, with and without the three dots TikTok uses. */
    static final String FROM_SUB = "Готовим вашу ленту...";
    static final String FROM_SUB_ALT = "Готовим вашу ленту…";
    static final String TO_SUB = "аыоыыаааоо";

    public static CharSequence swap(CharSequence text) {
        if (text == null) return null;
        String trimmed = text.toString().trim();
        if (FROM.equals(trimmed)) return TO;
        if (FROM_SUB.equals(trimmed) || FROM_SUB_ALT.equals(trimmed)) return TO_SUB;
        return text;
    }
}
