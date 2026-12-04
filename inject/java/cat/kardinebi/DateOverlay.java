package cat.kardinebi;

import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.TextView;

import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * The publication date on every feed cell, not only on the one that happens to
 * be selected.
 *
 * A feed cell is recycled, and the same author row is handed a different post
 * every few seconds. So the date belongs to the *view* rather than to the
 * screen: each author row that was told what it is showing keeps its own line
 * and gets it painted back whenever it is on screen. Tapping any of them opens
 * the same sheet, with that cell's post behind it.
 *
 * The row TikTok draws its own time in is used when it can be found; when it
 * cannot, that cell simply shows no date rather than a guessed one.
 */
final class DateOverlay {

    private DateOverlay() {}

    /** Words TikTok has used for its own time row across releases. */
    private static final String[] DATE_ID_WORDS = {
            "posttime", "post_time", "post_time_view", "video_date", "video_time",
            "publish_time", "publication_time", "timestamp", "create_time",
            "feed_time", "tvdate", "date_label", "author_date"
    };

    /** One author row, the date it is showing, and the line it was written on. */
    private static final class Cell {
        String date;
        long seconds;
        long retriedAt;
        long lookedAt;
        View label;
        CharSequence original;
        java.lang.ref.WeakReference<Object> post;
        float alpha = 1f;
        int visibility = View.VISIBLE;
        boolean applied;

        Cell(String date) {
            this.date = date;
        }
    }

    private static final Map<View, Cell> CELLS = new WeakHashMap<View, Cell>();
    /** The row is a hint, not a label: it must not cover the video. */
    private static final float DATE_ALPHA = 0.7f;
    /** How long a cell that has no date row is left alone before looking again. */
    private static final long LOOK_AGAIN = 2500L;
    /** A failed lookup must not be repeated for every cell on every frame. */
    private static final long PANEL_AGAIN = 300L;
    private static ViewTreeObserver watched;
    private static ViewTreeObserver.OnPreDrawListener observer;
    private static View root;
    private static long paintedAt;
    private static volatile String selectedAid;

    private static View[] scratch = new View[0];
    private static final android.graphics.Rect VISIBLE = new android.graphics.Rect();
    private static View panelRoot;
    private static boolean panelValue;
    private static long panelAt;

    /** Resource names and ids do not change while the app runs: ask once. */
    private static final Map<Integer, String> NAMES = new java.util.HashMap<Integer, String>();
    private static final Map<String, int[]> DATE_IDS = new java.util.HashMap<String, int[]>();

    /** Called for every author row, with the post it is now showing. */
    static void register(View view, String text) {
        register(view, text, null);
    }

    static void register(View view, String text, String author) {
        register(view, text, author, 0L);
    }

    static void register(View view, String text, String author, long seconds) {
        register(view, text, author, seconds, null);
    }

    static void register(View view, String text, String author, long seconds, Object post) {
        if (view == null) return;
        Cell cell = new Cell(text);
        cell.seconds = seconds;
        cell.post = post == null ? null : new java.lang.ref.WeakReference<Object>(post);
        Cell previous;
        synchronized (CELLS) {
            previous = CELLS.put(view, cell);
        }
        // A recycled cell must not keep the previous post's date if this one
        // has none: put TikTok's own text back before the new bind paints.
        if (previous != null) restore(previous);
        watch(view.getRootView());
        if (onScreen(view)) paint(view, openNow(view.getRootView()));
    }

    static void unregister(View view) {
        if (view == null) return;
        Cell cell;
        synchronized (CELLS) {
            cell = CELLS.remove(view);
        }
        if (cell != null) restore(cell);
    }

    static void clear() {
        synchronized (CELLS) {
            for (Cell cell : CELLS.values()) restore(cell);
            CELLS.clear();
        }
    }

    /** Which post the date that was last tapped belongs to. */
    static void selected(String aid) {
        selectedAid = aid;
    }

    static String selected() {
        return selectedAid;
    }

    // ------------------------------------------------------------- watching

    /**
     * One listener for the window, however many cells there are.
     *
     * A cell is painted when it is attached and again whenever the window is
     * about to draw, because the row it borrows can be rewritten by TikTok
     * between frames and a paint costs a string comparison when nothing moved.
     */
    private static void watch(View view) {
        if (view == null) return;
        root = view;
        ViewTreeObserver tree = view.getViewTreeObserver();
        if (observer != null && watched != null && watched.isAlive() && watched == tree) return;
        if (watched != null && watched.isAlive() && observer != null) {
            watched.removeOnPreDrawListener(observer);
        }
        watched = tree;
        observer = () -> {
            paintAll();
            return true;
        };
        tree.addOnPreDrawListener(observer);
    }

    private static void paintAll() {
        long now = android.os.SystemClock.uptimeMillis();
        if (now - paintedAt < 150L) return;
        paintedAt = now;
        View[] views;
        int size;
        synchronized (CELLS) {
            size = CELLS.size();
            if (scratch.length < size) scratch = new View[Math.max(8, size)];
            views = CELLS.keySet().toArray(scratch);
        }
        View lastRoot = null;
        boolean open = false;
        for (int i = 0; i < size; i++) {
            View view = views[i];
            if (view == null || !onScreen(view)) continue;
            View cellRoot = view.getRootView();
            if (cellRoot != lastRoot) {
                lastRoot = cellRoot;
                open = openNow(cellRoot);
            }
            paint(view, open);
        }
    }

    /**
     * Whether the comments sheet is over this window, asked once and remembered
     * for a moment. The answer is read from the whole view tree, so asking it
     * for every cell on every frame was the cost that made dates feel heavy.
     */
    private static boolean openNow(View viewRoot) {
        long now = android.os.SystemClock.uptimeMillis();
        if (viewRoot == panelRoot && now - panelAt < PANEL_AGAIN) return panelValue;
        panelRoot = viewRoot;
        panelAt = now;
        panelValue = Dim.panelOpen(viewRoot);
        return panelValue;
    }

    /** Attached and actually on the screen, not merely still in a recycled cell. */
    private static boolean onScreen(View view) {
        if (view == null || !view.isShown() || !view.isAttachedToWindow()) return false;
        try {
            return view.getGlobalVisibleRect(VISIBLE) && VISIBLE.width() > 0 && VISIBLE.height() > 0;
        } catch (Throwable ignored) {
            return true;
        }
    }

    /** Reconnect to a window that has just been redrawn, keeping what is known. */
    static void resume(View view) {
        if (view == null) return;
        watch(view);
        paintAll();
    }

    /** Reconnect after the window comes back, without waiting for a new bind. */
    static void update() {
        if (!Dates.isEnabled()) {
            clear();
            return;
        }
        View any = root;
        if (any != null) watch(any);
        paintAll();
    }

    // -------------------------------------------------------------- drawing

    private static void paint(View cellView, boolean open) {
        Cell cell;
        synchronized (CELLS) {
            cell = CELLS.get(cellView);
        }
        if (cell == null) return;
        if (!Dates.isEnabled()) {
            restore(cell);
            return;
        }
        if (cell.date == null && !resolve(cell, cellView)) return;
        try {
            View label = cell.label;
            if (label == null || label.getParent() == null || !label.isAttachedToWindow()
                    || label.getRootView() != cellView.getRootView()) {
                // Only TikTok's own date line is written to. The mod never adds
                // a view of its own: a cell that has no date row simply shows
                // none, instead of a second, differently styled date under it.
                long now = android.os.SystemClock.uptimeMillis();
                if (now - cell.lookedAt < LOOK_AGAIN) return;
                cell.lookedAt = now;
                label = find(cellView);
                if (label == null) return;
                cell.label = label;
                cell.original = label instanceof TextView ? ((TextView) label).getText() : null;
                cell.alpha = label.getAlpha();
                cell.visibility = label.getVisibility();
                if (label instanceof TextView) Fonts.apply((TextView) label);
                if (label instanceof TextView) {
                    final View source = cellView;
                    label.setOnClickListener(tap -> DateInfo.open(tap, source));
                }
            }
            if (!(label instanceof TextView)) return;
            TextView text = (TextView) label;
            CharSequence current = text.getText();
            if (cell.applied && current != null && !cell.date.contentEquals(current)) {
                cell.original = current;
            }
            if (!cell.date.contentEquals(text.getText() == null ? "" : text.getText())) {
                text.setText(cell.date);
            }
            // Plain white, semi-transparent, in both themes.
            if (text.getCurrentTextColor() != 0xFFFFFFFF) text.setTextColor(0xFFFFFFFF);
            if (Math.abs(text.getAlpha() - DATE_ALPHA) > 0.001f) text.setAlpha(DATE_ALPHA);
            int next = open ? View.GONE : View.VISIBLE;
            if (text.getVisibility() != next) text.setVisibility(next);
            cell.applied = true;
        } catch (Throwable error) {
            Diary.note("date paint: " + error.getClass().getSimpleName());
        }
    }

    /**
     * Ask a row that was bound before its model carried a time once more.
     *
     * The answer is rare -- a model is normally complete at bind time -- so a
     * cell is only asked again after {@link #LOOK_AGAIN}, and the post is held
     * weakly: a stale cell can never keep a model alive.
     */
    private static boolean resolve(Cell cell, View view) {
        long now = android.os.SystemClock.uptimeMillis();
        if (now - cell.retriedAt < LOOK_AGAIN) return false;
        cell.retriedAt = now;
        Object post = cell.post == null ? null : cell.post.get();
        if (post == null) return false;
        long seconds = Dates.secondsOf(post);
        if (seconds <= 0L) return false;
        String next = Dates.label(seconds, System.currentTimeMillis() / 1000L);
        if (next == null) return false;
        cell.seconds = seconds;
        cell.date = next;
        DateInfo.Data data = DateInfo.Data.of(post, seconds);
        if (data != null) view.setTag(DateInfo.CELL_TAG, data);
        return true;
    }

    private static void restore(Cell cell) {
        View label = cell.label;
        cell.label = null;
        if (!(label instanceof TextView) || !cell.applied) return;
        TextView text = (TextView) label;
        try {
            if (cell.date != null
                    && cell.date.contentEquals(text.getText() == null ? "" : text.getText())) {
                text.setText(cell.original);
            }
            text.setAlpha(cell.alpha);
            text.setVisibility(cell.visibility);
            text.setOnClickListener(null);
        } catch (Throwable ignored) {
        }
        cell.applied = false;
    }

    /**
     * TikTok's own time row inside this cell.
     *
     * It is found by what it is named, never by guessing from the text: a view
     * counter or a caption that happens to look like a date must not be
     * rewritten, and the row itself is the only place the date belongs.
     */
    private static View find(View cell) {
        View named = search(cell, 0, new int[]{400});
        View byId = byIdentifier(cell);
        // A row TikTok has hidden because it had no time is still the row to
        // write to. A visible one always wins over a hidden one.
        if (named == null) return byId;
        if (byId != null && byId.isShown() && !named.isShown()) return byId;
        return named;
    }

    /** Ask the app's own resources for a date row id instead of trusting one build's numbering. */
    private static View byIdentifier(View cell) {
        try {
            String pkg = cell.getContext().getPackageName();
            int[] ids;
            synchronized (DATE_IDS) {
                ids = DATE_IDS.get(pkg);
            }
            if (ids == null) {
                ids = new int[DATE_ID_WORDS.length];
                boolean any = false;
                for (int i = 0; i < DATE_ID_WORDS.length; i++) {
                    ids[i] = cell.getResources().getIdentifier(DATE_ID_WORDS[i], "id", pkg);
                    if (ids[i] != 0) any = true;
                }
                // An empty table is asked again later rather than remembered as empty.
                if (any) {
                    synchronized (DATE_IDS) {
                        if (DATE_IDS.size() < 8) DATE_IDS.put(pkg, ids);
                    }
                }
            }
            View hidden = null;
            for (int id : ids) {
                if (id == 0) continue;
                View view = cell.findViewById(id);
                if (!(view instanceof TextView)) continue;
                if (view.isShown()) return view;
                if (hidden == null) hidden = view;
            }
            return hidden;
        } catch (Throwable ignored) {
        }
        return null;
    }

    static boolean isDateId(String name) {
        return isDateName(name);
    }

    private static View search(View view, int depth, int[] budget) {
        if (view == null || depth > 18 || budget[0]-- <= 0) return null;
        if (view instanceof TextView && isDateName(resourceName(view))) {
            return view;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            int many = Math.min(group.getChildCount(), 80);
            View hidden = null;
            for (int i = 0; i < many; i++) {
                View found = search(group.getChildAt(i), depth + 1, budget);
                if (found == null) continue;
                if (found.getVisibility() == View.VISIBLE) return found;
                if (hidden == null) hidden = found;
            }
            return hidden;
        }
        return null;
    }

    private static String resourceName(View view) {
        try {
            int id = view.getId();
            if (id == 0 || id == -1) return "";
            Integer key = Integer.valueOf(id);
            synchronized (NAMES) {
                String known = NAMES.get(key);
                if (known != null) return known;
            }
            String name = String.valueOf(view.getResources().getResourceEntryName(id))
                    .toLowerCase(java.util.Locale.ROOT);
            synchronized (NAMES) {
                if (NAMES.size() < 1024) NAMES.put(key, name);
            }
            return name;
        } catch (Throwable ignored) {
            return "";
        }
    }

    private static boolean isDateName(String name) {
        if (name == null || name.length() == 0) return false;
        for (String word : DATE_ID_WORDS) if (name.contains(word)) return true;
        return false;
    }


}
