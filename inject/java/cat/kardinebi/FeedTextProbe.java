package cat.kardinebi;

/**
 * Used to record the text TikTok puts on the feed author line, so the date row
 * could be placed exactly.
 *
 * That placement is settled, and the recording ran on every author line the
 * feed bound: a string built and a journal line written for each, which filled
 * the journal and pushed the messages worth keeping out of it. The hook is
 * kept so the patch point stays the same, but it now costs a call and nothing
 * else.
 */
final class FeedTextProbe {

    private FeedTextProbe() {}

    public static void seen(CharSequence text) {
        // deliberately empty: see above
    }
}
