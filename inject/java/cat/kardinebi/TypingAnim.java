package cat.kardinebi;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.SpannableStringBuilder;
import android.text.Spannable;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.widget.EditText;
import android.widget.TextView;

/**
 * Three ways text appears in the mod:
 *   0 plain: shown at once;
 *   1 typewriter: each new letter fades in quickly, pauses after punctuation;
 *   2 wave: new letters start in the accent colour and settle into the text colour, one after another.
 * Only the letters that were just added are animated. Each run is tied to its view by a token,
 * so a new run cancels the old one.
 */
final class TypingAnim {

    static final int NORMAL = 0;
    static final int TYPEWRITER = 1;
    static final int WAVE = 2;
    static final String KEY = "typing_anim";
    static final String[] NAMES = {"Обычная", "Печать с курсором", "Волна по буквам"};

    /** Tag key for the run token: View tag keys must be app-specific ids (high byte >= 2). */
    private static final int TOKEN_KEY = 0x4B4D5441;
    private static final Handler UI = new Handler(Looper.getMainLooper());
    private static int tokens;

    private TypingAnim() {}

    static int mode(Context context) {
        try {
            return Math.max(0, Math.min(2, AccountAppearance.prefs(context).getInt(KEY, NORMAL)));
        } catch (Throwable ignored) {
            return NORMAL;
        }
    }

    static void setMode(Context context, int mode) {
        AccountAppearance.prefs(context).edit().putInt(KEY, Math.max(0, Math.min(2, mode))).apply();
    }

    /** Plays the chosen style on a whole text, used for the examples in the dialog. */
    static void play(TextView view, CharSequence text, int mode) {
        if (view == null || text == null) return;
        String s = text.toString();
        if (mode == NORMAL) {
            view.setText(s);
            return;
        }
        SpannableStringBuilder all = new SpannableStringBuilder(s);
        animate(view, all, 0, s.length(), mode);
    }

    /**
     * Connects a field to a preview line under it: what is typed appears in the preview
     * with the chosen style, and only the newly added letters are animated.
     */
    static void attachPreview(final EditText input, final TextView preview, final Context context) {
        final int[] pending = {0, 0};
        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                pending[0] = start;
                pending[1] = count;
            }
            @Override public void afterTextChanged(Editable text) {
                int start = pending[0];
                int count = pending[1];
                pending[1] = 0;
                String now = text.toString();
                int mode = mode(context);
                SpannableStringBuilder next = new SpannableStringBuilder(now);
                if (count > 0 && mode != NORMAL && start >= 0 && start + count <= now.length()) {
                    animate(preview, next, start, count, mode);
                } else {
                    preview.setText(next);
                    preview.setTag(TOKEN_KEY, ++tokens);
                }
            }
        });
    }

    private static void animate(final TextView view, final Spannable text, final int start, final int count,
                                final int mode) {
        final int token = ++tokens;
        view.setTag(TOKEN_KEY, token);
        final int base = view.getCurrentTextColor();
        final int accent = Accent.colour();
        final boolean wave = mode == WAVE;
        final long duration = wave ? 320 : 170;
        final long stagger = wave ? 40 : 0;
        final ForegroundColorSpan[] spans = new ForegroundColorSpan[count];
        for (int k = 0; k < count; k++) {
            int at = start + k;
            if (at < 0 || at >= text.length()) continue;
            spans[k] = new ForegroundColorSpan(wave ? accent : withAlpha(base, 0));
            text.setSpan(spans[k], at, at + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        view.setText(text);
        final long began = System.currentTimeMillis();
        final long total = Math.max(0, count - 1) * stagger + duration;
        UI.post(new Runnable() {
            @Override public void run() {
                if (!ownedBy(view, token)) return;
                long t = System.currentTimeMillis() - began;
                boolean done = true;
                for (int k = 0; k < count; k++) {
                    if (spans[k] == null) continue;
                    int at = text.getSpanStart(spans[k]);
                    int end = text.getSpanEnd(spans[k]);
                    text.removeSpan(spans[k]);
                    if (at < 0) { spans[k] = null; continue; }
                    float p = clamp((t - k * stagger) / (float) duration);
                    if (p < 1f) done = false;
                    float e = 1f - (float) Math.pow(1f - p, 3);
                    int colour = wave ? mix(accent, base, e) : base;
                    spans[k] = new ForegroundColorSpan(withAlpha(colour, Math.round(e * 255f)));
                    text.setSpan(spans[k], at, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                }
                view.setText(text);
                if (!done && t < total + 100) {
                    UI.postDelayed(this, 16);
                } else {
                    for (ForegroundColorSpan span : spans) if (span != null) text.removeSpan(span);
                    view.setText(text.toString());
                }
            }
        });
    }

    private static boolean ownedBy(TextView view, int token) {
        Object tag = view.getTag(TOKEN_KEY);
        return tag instanceof Integer && ((Integer) tag) == token;
    }

    private static float clamp(float v) {
        return Math.max(0f, Math.min(1f, v));
    }

    private static int mix(int a, int b, float t) {
        int ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
        int br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
        int r = Math.round(ar + (br - ar) * t);
        int g = Math.round(ag + (bg - ag) * t);
        int bl = Math.round(ab + (bb - ab) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    private static int withAlpha(int colour, int alpha) {
        return (colour & 0x00FFFFFF) | (Math.max(0, Math.min(255, alpha)) << 24);
    }
}
