package cat.kardinebi;

import android.content.Context;
import android.content.SharedPreferences;

import java.lang.reflect.Method;

/** Publication date for TikTok 47.4.42, scoped to native video renderers and author rows. */
public final class Dates {
    static void reloadSettings(){on=null;DateOverlay.update();}

    private Dates() {}

    public static final String KEY = "always_date";

    private static volatile Boolean on;
    private static final android.os.Handler MAIN = new android.os.Handler(android.os.Looper.getMainLooper());
    /** Full publication data of the post that is on screen, for the date sheet. */
    static volatile DateInfo.Data selectedInfo;

    /** Bind at view creation; the adapter may not have delivered the post yet. */
    public static void bindAuthor(Object holder) {
        if (holder == null) return;
        // resolvePost walks TikTok's fields; a shape it does not know throws,
        // and this runs inside TikTok's own onViewCreated.
        try {
            bindAuthor(holder, resolvePost(holder));
        } catch (Throwable error) {
            Diary.note("date cell bind: " + error.getClass().getSimpleName());
        }
    }

    /**
     * The cell bind itself: every recycled author row passes through here.
     *
     * The holder is a component and the argument it was handed is what TikTok
     * calls a VideoItemParams; the post is taken out of it with the same shape
     * rule as everywhere else, so nothing here names a TikTok field.
     */
    public static void bindAuthorCell(Object holder, Object params) {
        if (holder == null) return;
        try {
            Object post = first(params, "getAweme", "getItem");
            if (post == null) post = NativeRead.get(NativeRead.item(holder), "getAweme");
            if (post == null) post = resolvePost(holder);
            bindAuthor(holder, post);
        } catch (Throwable error) {
            Diary.note("date cell bind: " + error.getClass().getSimpleName());
        }
    }

    /**
     * Bind again when a recycled author cell receives its new Aweme model.
     *
     * This is the one that matters: the row is shown for every cell in the
     * feed as the cell is bound, not only for the one the person is watching.
     * Whatever it reports is put on that cell and stays there until the cell
     * is handed a different post.
     */
    public static void bindAuthor(Object holder, Object post) {
        if (holder == null) return;
        if (post == null) post = resolvePost(holder);
        Object content = first(holder, "getContentView", "getView", "itemView", "getItemView", "Xb");
        if (!(content instanceof android.view.View) && holder instanceof android.view.View) content = holder;
        if (!(content instanceof android.view.View)) return;
        final android.view.View view = (android.view.View) content;
        final Object shown = post;
        final long timestamp = createdAt(post);
        final DateInfo.Data info = DateInfo.Data.of(post, timestamp);
        // The author is not needed to find the named date row; the sheet takes
        // it from Data, so this bind does not pay for a second reflection walk.
        MAIN.post(() -> bindView(view, shown, timestamp, info, null));
    }

    /**
     * The work, on the main thread, where the views are.
     *
     * A cell that has been given a post keeps the date under its author for as
     * long as it is showing that post -- attached, detached and attached again
     * by recycling included -- which is what makes it appear on every video
     * and not only on the one the feed happens to be playing.
     */
    static void bindView(android.view.View view, Object post, long timestamp,
                         DateInfo.Data info, String author) {
        if (view == null) return;
        String aid = NativeRead.aid(post);
        if (aid == null) aid = "";
        // The sheet is the authority: show the same create time it opens with.
        // A model whose create time could not be read has a zero there; the
        // author-row timestamp is then the better answer, not a reason to hide.
        long published = info != null ? info.seconds : 0L;
        if (published <= 0L) published = timestamp;
        final String publication = published > 0L
                ? label(published, System.currentTimeMillis() / 1000L) : null;
        String who = author != null ? author : info != null ? info.author : null;
        // A post whose id cannot be read still has a publication time, and the
        // time is what the row is for: the id only says which post a tap is
        // about, and the sheet falls back to the one on screen for that.
        if (publication == null) {
            view.setTag(0x7e0d0334, aid.length() == 0 ? null : aid);
            view.setTag(DateInfo.CELL_TAG, info);
            // The model can arrive before its create time does. Keeping the
            // cell registered lets the date appear when the time is filled in,
            // and makes a recycled cell drop the previous post's date now.
            DateOverlay.register(view, null, who, 0L, aid.length() == 0 ? null : post);
            return;
        }
        view.setTag(0x7e0d0334, aid);
        if (info != null) view.setTag(DateInfo.CELL_TAG, info);
        DateOverlay.register(view, publication, who, published, post);
    }

    private static Object resolvePost(Object holder) {
        Object current = holder;
        for (int depth = 0; depth < 4 && current != null; depth++) {
            String aid = NativeRead.aid(current);
            if (aid != null && !aid.isEmpty() && createdAt(current) > 0L) return current;
            Object next = first(current, "getAweme", "getItem", "getAwemeModel",
                    "getCurrentAweme", "getModel", "getVideoItem", "getContent");
            if (next == null || next == current) {
                Object fallback = NativeRead.item(current);
                if (fallback == null || fallback == current) break;
                next = fallback;
            }
            current = next;
        }
        return current == null ? holder : current;
    }

    private static Object first(Object target, String... accessors) {
        if (target == null) return null;
        for (String name : accessors) {
            Object value = get(target, name);
            if (value != null) return value;
        }
        return null;
    }

    /**
     * A no-argument getter, looked up once per class and name.
     *
     * Looking a method up means asking the class and catching the miss, and a
     * feed binds hundreds of rows a minute: without this table every bind paid
     * for the same failed lookups again, which is exactly the kind of work that
     * shows up as a stutter while scrolling.
     */
    private static Object get(Object target, String name) {
        if (target == null) return null;
        java.lang.reflect.Method method = method(target.getClass(), name);
        if (method == null) return null;
        try {
            return method.invoke(target);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static final java.util.Map<String, Method> METHODS =
            new java.util.HashMap<String, Method>();
    private static final java.util.Set<String> NO_METHODS =
            new java.util.HashSet<String>();

    private static Method method(Class<?> type, String name) {
        String key = type.getName() + "#" + name;
        synchronized (METHODS) {
            if (NO_METHODS.contains(key)) return null;
            Method known = METHODS.get(key);
            if (known != null) return known;
        }
        Method found = null;
        try {
            found = type.getMethod(name);
        } catch (Throwable ignored) {
            try {
                found = type.getDeclaredMethod(name);
            } catch (Throwable alsoIgnored) {
            }
        }
        if (found != null) {
            try {
                found.setAccessible(true);
            } catch (Throwable ignored) {
            }
        }
        synchronized (METHODS) {
            if (found == null) {
                if (NO_METHODS.size() < 512) NO_METHODS.add(key);
            } else if (METHODS.size() < 512) {
                METHODS.put(key, found);
            }
        }
        return found;
    }

    private static final java.util.Map<String, java.lang.reflect.Field> FIELDS =
            new java.util.HashMap<String, java.lang.reflect.Field>();
    private static final java.util.Set<String> NO_FIELDS =
            new java.util.HashSet<String>();

    private static java.lang.reflect.Field field(Class<?> type, String name) {
        String key = type.getName() + "#" + name;
        synchronized (FIELDS) {
            if (NO_FIELDS.contains(key)) return null;
            java.lang.reflect.Field known = FIELDS.get(key);
            if (known != null) return known;
        }
        java.lang.reflect.Field found = null;
        for (Class<?> at = type; at != null && found == null; at = at.getSuperclass()) {
            try {
                found = at.getDeclaredField(name);
            } catch (Throwable ignored) {
            }
        }
        if (found != null) {
            try {
                found.setAccessible(true);
            } catch (Throwable ignored) {
            }
        }
        synchronized (FIELDS) {
            if (found == null) {
                if (NO_FIELDS.size() < 512) NO_FIELDS.add(key);
            } else if (FIELDS.size() < 512) {
                FIELDS.put(key, found);
            }
        }
        return found;
    }

    /** Every name a publication time has been seen under, in the order they are trusted. */
    private static final String[] TIME_GETTERS = {
            "getCreateTime", "getCreateTimeSeconds", "getCreateTimeStamp",
            "getCreateTimeMillis", "getCreateTimeMicros", "getCreateTimeUs",
            "getPublishTime", "getAwemeCreateTime"};

    private static final String[] TIME_FIELDS = {
            "createTime", "create_time", "publishTime", "publish_time",
            "createTimeSeconds", "createTimeMillis", "awemeCreateTime"};

    /**
     * The publication time of a post, in seconds.
     *
     * One getter can answer zero while another holds the value, so a zero is
     * not an answer and the next name is asked. Whatever comes back is brought
     * to seconds first, so a model that reports milliseconds or microseconds
     * is understood rather than shown as a date in the year 50000.
     */
    static long createdAt(Object post) {
        long seconds = findTime(post);
        if (seconds <= 0L && post != null) {
            // none of the known getters or fields answered: this post has no readable
            // publish time at all, as opposed to one that was read and then rejected
            // One line per kind of post, not one per bind: a feed has many cells
            // and a journal line is a write to disk.
            String kind = post.getClass().getSimpleName();
            synchronized (REPORTED) {
                if (REPORTED.add(kind) && REPORTED.size() <= 40) {
                    Diary.note("date: no create-time field on " + kind);
                }
            }
        }
        return seconds;
    }

    private static final java.util.HashSet<String> REPORTED = new java.util.HashSet<>();
    private static final java.util.HashSet<Long> REJECTED = new java.util.HashSet<>();

    /** The same lookup, without a journal line: used while probing views. */
    private static long findTime(Object post) {
        if (post == null) return 0L;
        for (String name : TIME_GETTERS) {
            Object value = get(post, name);
            if (value instanceof Number) {
                long seconds = toSeconds(((Number) value).longValue());
                if (plausible(seconds)) return seconds;
            }
        }
        Class<?> type = post.getClass();
        for (String name : TIME_FIELDS) {
            java.lang.reflect.Field field = field(type, name);
            if (field == null) continue;
            try {
                Object value = field.get(post);
                if (value instanceof Number) {
                    long seconds = toSeconds(((Number) value).longValue());
                    if (plausible(seconds)) return seconds;
                }
            } catch (Throwable ignored) {
            }
        }
        return 0L;
    }

    /** Seconds since the epoch, from a value in seconds, milliseconds, microseconds or nanoseconds. */
    static long toSeconds(long raw) {
        if (raw <= 0L) return 0L;
        if (raw > 100000000000000000L) return raw / 1000000000L; // nanoseconds
        if (raw > 100000000000000L) return raw / 1000000L;      // microseconds
        if (raw > 100000000000L) return raw / 1000L;            // milliseconds
        return raw;
    }

    /** A time the app can honestly show: after 2001, and not far in the future. */
    static boolean plausible(long seconds) {
        return seconds >= 1000000000L
                && seconds <= System.currentTimeMillis() / 1000L + 86400L;
    }

    /** The publication time of a post in seconds, or zero. Shared with the date sheet. */
    static long secondsOf(Object post) {
        return findTime(post);
    }

    public static boolean isEnabled() {
        Boolean known = on;
        if (known != null) return known.booleanValue();
        SharedPreferences prefs = prefs();
        if (prefs == null) return false;
        boolean value = prefs.getBoolean(KEY, true);
        on = Boolean.valueOf(value);
        return value;
    }

    public static void setEnabled(boolean enabled) {
        on = Boolean.valueOf(enabled);
        SharedPreferences prefs = prefs();
        if (prefs != null) prefs.edit().putBoolean(KEY, enabled).apply();
        MAIN.post(() -> DateOverlay.update());
    }

    /** Scoped by the patcher to caption renderers, not arbitrary model reads. */
    public static String getDesc(Object post) {
        if (post==null) return null;
        String original=null;
        try {
            Object value=post.getClass().getMethod("getDesc").invoke(post);
            original=value instanceof String ? (String)value : null;
            // The date has its own row next to the author, never inside a caption.
            return original;
        } catch (Throwable error) {Diary.note("date caption: "+error);return original;}
    }
    /**
     * Called when TikTok selects a feed cell.
     *
     * The date itself is already on every cell -- it is put there when the
     * author row is told which post it holds -- so this only remembers which
     * post the tap should describe. Registering the cell here as well was what
     * produced the second, differently drawn date on the playing video.
     */
    public static void bindPost(Object holder, Object post) {
        VideoActions.selected(holder, post);
        try {
            if (post == null) return;
            final android.view.View view = cellOf(holder);
            if (view == null) return;
            final long time = createdAt(post);
            final DateInfo.Data info = DateInfo.Data.of(post, time);
            final String aid = NativeRead.aid(post);
            final String author = authorOf(post);
            MAIN.post(() -> {
                selectedInfo = info;
                DateOverlay.selected(aid);
                if (view == null) return;
                if (aid != null && aid.length() > 0) view.setTag(0x7e0d0334, aid);
                if (info != null) view.setTag(DateInfo.CELL_TAG, info);
                // A cell that has never been bound still needs the date.
                bindView(view, post, time, info, author);
            });
        } catch (Throwable error) {
            Diary.note("visible date: " + error.getClass().getSimpleName());
        }
    }

    /** The view a component draws into, as a plain View. */
    private static android.view.View cellOf(Object holder) {
        Object content = first(holder, "getContentView", "getView", "getItemView", "Xb");
        if (!(content instanceof android.view.View) && holder instanceof android.view.View) {
            content = holder;
        }
        return content instanceof android.view.View ? (android.view.View) content : null;
    }

    private static String authorOf(Object post) {
        Object user = first(post, "getAuthor", "getUser", "getAuthorInfo");
        Object nick = first(user, "getNickname", "getNickName", "getUniqueId");
        return nick instanceof String ? (String) nick : null;
    }

    /**
     * The date the row shows: the exact day the date sheet reports, not an age.
     *
     * "2 дня" drifts while the cell stays on screen and is not the date the
     * sheet is about; the row writes the same calendar day the sheet shows.
     */
    static String label(long seconds,long now) {
        long raw=seconds;
        seconds=toSeconds(seconds);
        if (!plausible(seconds)) {
            // one line per rejected value, so a post with no visible date can be traced
            // to a bad or missing createdAt rather than guessed at -- and not one
            // per bind, which would be a disk write for every cell on screen
            synchronized (REJECTED) {
                if (REJECTED.add(raw) && REJECTED.size() <= 40) {
                    Diary.note("date: rejected raw=" + raw + " seconds=" + seconds);
                }
            }
            return null;
        }
        // One implementation, the sheet's: the row can only ever repeat the
        // header the tap opens, because it is the same call.
        return DateInfo.day(seconds);
    }

    private static SharedPreferences prefs() {
        Context context=Kardinebi.context();
        return context==null ? null : context.getSharedPreferences(Kardinebi.PREFS,Context.MODE_PRIVATE);
    }
}
