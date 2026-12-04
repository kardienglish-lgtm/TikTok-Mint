package cat.kardinebi;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * The journal, live, in a Material 3 window over whatever is on screen.
 *
 * The journal already records what the mod saw, but it is written to be read
 * later: the settings screen shows the last few lines and the file has the
 * rest. What was missing was seeing it *happen* -- which hook ran on this video
 * and which did not, why a date was refused, what a download asked for.
 *
 * This is a real Material 3 surface made of views, not a system overlay: a
 * rounded tonal card with a drag handle, a header with a count, a scrolling
 * monospaced body, and a row of fully rounded tonal buttons. Tapping the header
 * collapses it to one line; dragging the handle moves it out of the way.
 *
 * While it is open the journal is switched to "everything": DEBUG lines, which
 * the ordinary journal drops, are written too and repeats are no longer
 * suppressed. Closing puts that back but keeps every line that was collected,
 * so the copy button hands over the whole session and not just the screen.
 */
final class LiveLog {

    private LiveLog() {}

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final int MAX_LINES = 3000;

    private static android.view.WindowManager windows;
    private static LinearLayout card;
    private static LinearLayout head;
    private static ScrollView scroll;
    private static TextView body;
    private static TextView count;
    private static View handle;
    private static android.view.WindowManager.LayoutParams params;

    private static final List<String> LINES = new ArrayList<String>();
    private static final StringBuilder SHOWN = new StringBuilder();
    private static int shownLines;

    private static boolean paused;
    private static boolean collapsed;
    private static volatile boolean wanted;
    private static boolean listening;
    private static float dragX, dragY;

    private static final Diary.Listener LISTENER = line -> {
        if (wanted) MAIN.post(() -> append(line));
    };

    // ------------------------------------------------------------------ open

    static boolean canOpen(Context context) {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context);
    }

    static boolean isOpen() {
        return card != null;
    }

    static boolean isWanted() {
        return wanted;
    }

    /** Opens the window and makes the journal keep every line. Needs canOpen(). */
    static void open(Context context) {
        if (!canOpen(context)) return;
        wanted = true;
        listen();
        attach(context);
    }

    static void close() {
        wanted = false;
        unlisten();
        MAIN.post(LiveLog::remove);
    }

    /** Follow the app: live only while TikTok is in front; closed stays closed. */
    static void foreground(Context context, boolean front) {
        if (!wanted) return;
        if (!front) {
            unlisten();
            MAIN.post(LiveLog::remove);
            return;
        }
        if (card == null) {
            listen();
            attach(context);
        }
    }

    /** One listener, however many times opening or resuming asks for it. */
    private static void listen() {
        if (listening) return;
        listening = true;
        Diary.everything = true;
        Diary.listen(LISTENER);
    }

    private static void unlisten() {
        listening = false;
        Diary.everything = false;
        Diary.unlisten(LISTENER);
    }

    private static void attach(Context context) {
        if (card != null) return;
        final Context app = context.getApplicationContext();
        MAIN.post(() -> build(app));
    }

    // ----------------------------------------------------------------- build

    private static void build(Context context) {
        if (card != null || !wanted) return;
        final float density = context.getResources().getDisplayMetrics().density;
        Skin skin = Skin.material3(context);
        boolean dark = skin.dark();

        windows = (android.view.WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
        if (windows == null) return;

        card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable surface = new GradientDrawable();
        surface.setColor(dark ? 0xF21B231C : 0xF7EEF3EA);
        surface.setCornerRadius(24 * density);
        surface.setStroke(Math.max(1, Math.round(density)),
                (Accent.colour() & 0xFFFFFF) | 0x33000000);
        card.setBackground(surface);
        card.setElevation(12 * density);

        handle = new View(context);
        GradientDrawable grab = new GradientDrawable();
        grab.setColor((skin.text & 0xFFFFFF) | 0x33000000);
        grab.setCornerRadius(3 * density);
        handle.setBackground(grab);
        LinearLayout.LayoutParams handleWhere = new LinearLayout.LayoutParams(
                Math.round(34 * density), Math.round(4 * density));
        handleWhere.gravity = Gravity.CENTER_HORIZONTAL;
        handleWhere.topMargin = Math.round(8 * density);
        card.addView(handle, handleWhere);

        head = new LinearLayout(context);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(Math.round(16 * density), Math.round(8 * density),
                Math.round(6 * density), Math.round(4 * density));

        TextView title = new TextView(context);
        title.setText("Журнал · в реальном времени");
        title.setTextColor(skin.text);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        title.setSingleLine(true);
        head.addView(title, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        count = new TextView(context);
        count.setTextColor(skin.muted());
        count.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        count.setPadding(0, 0, Math.round(6 * density), 0);
        head.addView(count);

        head.addView(iconButton(context, "chevron", dark ? 0x33FFFFFF : 0x22000000, skin.text,
                v -> { collapsed = !collapsed; applyCollapsed(); }));
        head.addView(iconButton(context, "close", dark ? 0x33FFFFFF : 0x22000000, skin.text,
                v -> close()));
        card.addView(head, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(true);
        body = new TextView(context);
        body.setTextColor(skin.text);
        body.setTypeface(Typeface.MONOSPACE);
        body.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
        body.setLineSpacing(0, 1.12f);
        body.setTextIsSelectable(true);
        body.setPadding(Math.round(14 * density), Math.round(4 * density),
                Math.round(14 * density), Math.round(4 * density));
        scroll.addView(body, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        card.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.round(240 * density)));

        LinearLayout actions = new LinearLayout(context);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setPadding(Math.round(6 * density), Math.round(4 * density),
                Math.round(6 * density), Math.round(8 * density));
        final TextView pause = pill(context, skin, "Пауза", v -> {
            paused = !paused;
            ((TextView) v).setText(paused ? "Дальше" : "Пауза");
            if (!paused) flushAll();
        });
        actions.addView(pause);
        actions.addView(pill(context, skin, "Копировать", v -> copyAll(context)));
        actions.addView(pill(context, skin, "Очистить", v -> clearAll()));
        card.addView(actions, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        int type = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? android.view.WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : android.view.WindowManager.LayoutParams.TYPE_PHONE;
        int wide = context.getResources().getDisplayMetrics().widthPixels;
        // NOT_FOCUSABLE is what keeps the keyboard working in TikTok underneath:
        // a focusable overlay takes input focus, so no text field in the app
        // could ever be typed into while the journal was on screen.
        params = new android.view.WindowManager.LayoutParams(
                Math.min(Math.round(348 * density), wide - Math.round(16 * density)),
                android.view.WindowManager.LayoutParams.WRAP_CONTENT, type,
                android.view.WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | android.view.WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                android.graphics.PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.START;
        params.x = Math.round(8 * density);
        params.y = Math.round(56 * density);
        dragX = params.x;
        dragY = params.y;
        drag(density);

        try {
            windows.addView(card, params);
        } catch (Throwable error) {
            Diary.note("live log: " + error.getClass().getSimpleName());
            card = null;
            return;
        }
        synchronized (LINES) { LINES.clear(); }
        SHOWN.setLength(0);
        shownLines = 0;
        for (String line : Diary.lines()) append(line);
    }

    /** Drag by the handle or the header; a tap on the header collapses it. */
    private static void drag(final float density) {
        final View.OnTouchListener listener = new View.OnTouchListener() {
            private float downX, downY;
            private boolean moved;

            @Override
            public boolean onTouch(View view, MotionEvent event) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = event.getRawX();
                        downY = event.getRawY();
                        moved = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        float dx = event.getRawX() - downX;
                        float dy = event.getRawY() - downY;
                        if (Math.abs(dx) > 6 * density || Math.abs(dy) > 6 * density) moved = true;
                        params.x = Math.round(dragX + dx);
                        params.y = Math.round(dragY + dy);
                        try {
                            if (windows != null && card != null) windows.updateViewLayout(card, params);
                        } catch (Throwable ignored) { }
                        return true;
                    case MotionEvent.ACTION_UP:
                        dragX = params.x;
                        dragY = params.y;
                        if (!moved) { collapsed = !collapsed; applyCollapsed(); }
                        return true;
                    default:
                        return false;
                }
            }
        };
        // The whole header drags too: a 4 dp grab handle alone was too small a
        // target to hit, which read as a window that could not be moved.
        handle.setOnTouchListener(listener);
        head.setOnTouchListener(listener);
    }

    private static void applyCollapsed() {
        if (scroll != null) scroll.setVisibility(collapsed ? View.GONE : View.VISIBLE);
        if (card != null && card.getChildCount() > 3) {
            View actions = card.getChildAt(card.getChildCount() - 1);
            actions.setVisibility(collapsed ? View.GONE : View.VISIBLE);
        }
    }

    // ---------------------------------------------------------------- drawing

    private static void append(String line) {
        if (line == null) return;
        synchronized (LINES) {
            LINES.add(line);
            while (LINES.size() > MAX_LINES) LINES.remove(0);
        }
        if (paused) return;
        add(line);
    }

    /** Everything held while paused, written in one go. */
    private static void flushAll() {
        if (body == null) return;
        List<String> copy;
        synchronized (LINES) { copy = new ArrayList<String>(LINES); }
        SHOWN.setLength(0);
        shownLines = 0;
        int from = Math.max(0, copy.size() - MAX_LINES);
        for (int i = from; i < copy.size(); i++) add(copy.get(i));
    }

    private static void add(String line) {
        if (body == null) return;
        if (shownLines > 0) SHOWN.append('\n');
        SHOWN.append(line);
        shownLines++;
        while (shownLines > MAX_LINES) {
            int cut = SHOWN.indexOf("\n");
            if (cut < 0) break;
            SHOWN.delete(0, cut + 1);
            shownLines--;
        }
        body.setText(SHOWN);
        if (count != null) count.setText(String.valueOf(shownLines));
        if (scroll != null) scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
    }

    private static void clearAll() {
        synchronized (LINES) { LINES.clear(); }
        Diary.clear();
        SHOWN.setLength(0);
        shownLines = 0;
        if (body != null) body.setText("");
        if (count != null) count.setText("0");
    }

    /**
     * The whole session in one paste: what is on screen, and everything kept
     * while the window was paused or scrolled past.
     */
    private static void copyAll(Context context) {
        StringBuilder out = new StringBuilder("mint — журнал ");
        out.append(new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US)
                .format(new java.util.Date())).append('\n');
        int total;
        synchronized (LINES) {
            total = LINES.size();
            for (String line : LINES) out.append(line).append('\n');
        }
        try {
            ClipboardManager board =
                    (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
            if (board != null) {
                board.setPrimaryClip(ClipData.newPlainText("mint", out.toString()));
            }
            Screen.say("Скопировано строк: " + total);
        } catch (Throwable error) {
            Diary.note("live log copy: " + error.getClass().getSimpleName());
        }
    }

    // ---------------------------------------------------------------- pieces

    /** A fully rounded M3 tonal button, the same shape whatever it says. */
    private static TextView pill(Context context, Skin skin, String label, View.OnClickListener then) {
        float density = context.getResources().getDisplayMetrics().density;
        TextView view = new TextView(context);
        view.setText(label);
        view.setTextColor(skin.text);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        view.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        view.setGravity(Gravity.CENTER);
        view.setSingleLine(true);
        view.setPadding(Math.round(10 * density), Math.round(9 * density),
                Math.round(10 * density), Math.round(9 * density));
        GradientDrawable shape = new GradientDrawable();
        shape.setColor((Accent.colour() & 0xFFFFFF) | 0x1F000000);
        shape.setCornerRadius(40 * density);
        view.setBackground(shape);
        view.setOnClickListener(then);
        Motion.press(view);
        LinearLayout.LayoutParams where = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        where.leftMargin = Math.round(3 * density);
        where.rightMargin = Math.round(3 * density);
        view.setLayoutParams(where);
        return view;
    }

    private static View iconButton(Context context, String glyph, int fill, int ink,
                                   View.OnClickListener then) {
        float density = context.getResources().getDisplayMetrics().density;
        TextView view = new TextView(context);
        view.setText(glyph.equals("close") ? "\u2715" : "\u2304");
        view.setTextColor(ink);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, glyph.equals("close") ? 13 : 15);
        view.setGravity(Gravity.CENTER);
        GradientDrawable shape = new GradientDrawable();
        shape.setShape(GradientDrawable.OVAL);
        shape.setColor(fill);
        view.setBackground(shape);
        view.setOnClickListener(then);
        Motion.press(view);
        int size = Math.round(30 * density);
        LinearLayout.LayoutParams where = new LinearLayout.LayoutParams(size, size);
        where.leftMargin = Math.round(4 * density);
        view.setLayoutParams(where);
        return view;
    }

    private static void remove() {
        if (card != null) {
            if (windows != null) {
                try { windows.removeViewImmediate(card); } catch (Throwable ignored) { }
            }
            card.setVisibility(View.GONE);
        }
        card = null;
        head = null;
        scroll = null;
        body = null;
        count = null;
        handle = null;
        params = null;
        collapsed = false;
        paused = false;
    }
}
