package cat.kardinebi;

import android.content.Context;
import android.os.Build;

import java.io.File;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.io.BufferedReader;
import java.io.FileReader;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The mod's journal. One line per event:
 *   HH:mm:ss.SSS LEVEL Class.method:line  message
 * Errors add their stack trace, trimmed to the frames that matter. The journal is
 * kept in memory and in a file under the mod's own folder, so it survives a restart.
 * Repeats of the same message within two seconds are dropped, so a loop cannot fill it.
 * A crash is written as an ERROR with its trace before the app closes.
 *
 * API used by the rest of the mod: note (info), detail (debug), warn, error, lines, clear.
 */
public final class Diary {

    public enum Level { DEBUG, INFO, WARN, ERROR }

    private static final int KEEP = 2000;
    private static final long REPEAT_MS = 2000;
    private static final long FILE_LIMIT = 400 * 1024;
    private static final String FILE = "kardinebi/journal.log";
    private static final String TAG_OWN = Diary.class.getName();

    private static final LinkedList<String> LINES = new LinkedList<String>();
    private static final Map<String, Long> LAST_SEEN = new HashMap<String, Long>();
    private static final SimpleDateFormat TIME = new SimpleDateFormat("HH:mm:ss.SSS", Locale.ROOT);
    private static Context app;
    private static boolean loaded;

    private Diary() {}

    public static synchronized void note(String line) { write(Level.INFO, line, null); }

    public static synchronized void detail(String line) { write(Level.DEBUG, line, null); }

    public static synchronized void warn(String line) { write(Level.WARN, line, null); }

    public static synchronized void error(String line, Throwable error) { write(Level.ERROR, line, error); }

    /** Starts the journal: loads the saved part, writes a device summary, and records crashes. */
    public static synchronized void install(Context context) {
        if (context == null || app != null) return;
        app = context.getApplicationContext();
        load();
        note("=== start ===");
        note("mod " + Version.MOD + " for TikTok " + Version.TIKTOK
                + " · device " + Build.MANUFACTURER + " " + Build.MODEL
                + " · Android " + Build.VERSION.RELEASE + " (SDK " + Build.VERSION.SDK_INT + ")"
                + " · ABI " + Build.SUPPORTED_ABIS[0]);
        final Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            try {
                error("uncaught crash in thread " + thread.getName(), error);
            } catch (Throwable ignored) { }
            if (previous != null) previous.uncaughtException(thread, error);
        });
    }

    /** Every line of the journal, oldest first. */
    public static synchronized List<String> lines() {
        return new ArrayList<String>(LINES);
    }

    /** Empties the journal, in memory and on disk. A new journal starts from here. */
    public static synchronized void clear() {
        LINES.clear();
        LAST_SEEN.clear();
        if (writer != null) {
            writer.close();
            writer = null;
        }
        if (app != null) new File(app.getFilesDir(), FILE).delete();
    }

    static final String KEY_ON = "diary_on";

    /** Cached answer to enabled(): this is asked on every DEBUG line. */
    private static volatile int enabledState;  // 0 unknown, 1 on, 2 off

    /** Whether the journal is written at all. On by default. */
    public static boolean enabled() {
        int state = enabledState;
        if (state != 0) return state == 1;
        // Too early to know; do not remember an answer taken before the
        // journal was installed.
        if (app == null) return true;
        boolean on;
        try {
            on = app.getSharedPreferences(Kardinebi.PREFS, Context.MODE_PRIVATE)
                    .getBoolean(KEY_ON, true);
        } catch (Throwable ignored) {
            on = true;
        }
        enabledState = on ? 1 : 2;
        return on;
    }

    public static void setEnabled(Context context, boolean on) {
        enabledState = on ? 1 : 2;
        try {
            context.getSharedPreferences(Kardinebi.PREFS, Context.MODE_PRIVATE).edit()
                    .putBoolean(KEY_ON, on).apply();
        } catch (Throwable ignored) {
        }
    }

    /** Everything mode: every line, DEBUG included, no repeat suppression. Set by the live window. */
    static volatile boolean everything = false;

    /** Gets each line as it is written, for the live window. */
    public interface Listener { void line(String text); }
    private static final java.util.List<Listener> LISTENERS = new java.util.ArrayList<Listener>();

    public static synchronized void listen(Listener listener) { LISTENERS.add(listener); }
    public static synchronized void unlisten(Listener listener) { LISTENERS.remove(listener); }

    private static void write(Level level, String message, Throwable error) {
        if (!enabled()) return;
        // Debug lines belong to the live window: while it is closed they are not
        // kept at all, so closing it really does stop the journal from growing.
        final boolean all = everything;
        if (level == Level.DEBUG && !all) return;
        String where = where();
        String key = level + "|" + where + "|" + message;
        long now = System.currentTimeMillis();
        if (error == null && !all) {
            Long seen = LAST_SEEN.get(key);
            if (seen != null && now - seen < REPEAT_MS) return;
            LAST_SEEN.put(key, now);
        }
        StringBuilder entry = new StringBuilder();
        entry.append(TIME.format(now)).append(' ').append(level).append(' ').append(where)
             .append("  ").append(message);
        if (error != null) {
            for (String frame : trace(error)) entry.append('\n').append("    ").append(frame);
        }
        String text = entry.toString();
        LINES.add(text);
        while (LINES.size() > KEEP) LINES.removeFirst();
        if (level != Level.DEBUG || all) save(text);
        for (Listener listener : new java.util.ArrayList<Listener>(LISTENERS)) {
            try { listener.line(text); } catch (Throwable ignored) { }
        }
    }

    /** The first frame outside this journal: which class and method wrote the line. */
    private static String where() {
        StackTraceElement[] frames = new Throwable().getStackTrace();
        for (StackTraceElement frame : frames) {
            String name = frame.getClassName();
            if (name.equals(TAG_OWN)) continue;
            if (name.startsWith("cat.kardinebi")) {
                String simple = name.substring(name.lastIndexOf('.') + 1);
                return simple + "." + frame.getMethodName() + ":" + frame.getLineNumber();
            }
        }
        return "mod";
    }

    /** Trace of an error: its messages and the frames of this mod first, then up to 6 others. */
    private static List<String> trace(Throwable error) {
        List<String> out = new ArrayList<String>();
        Throwable current = error;
        int depth = 0;
        while (current != null && depth < 3) {
            out.add((depth == 0 ? "" : "caused by ") + current);
            int shown = 0;
            for (StackTraceElement frame : current.getStackTrace()) {
                if (frame.getClassName().startsWith("cat.kardinebi")) {
                    out.add("at " + frame);
                } else if (shown < 6) {
                    out.add("at " + frame);
                    shown++;
                }
                if (out.size() > 40) break;
            }
            current = current.getCause();
            depth++;
        }
        return out;
    }

    private static void load() {
        if (loaded || app == null) return;
        loaded = true;
        File file = new File(app.getFilesDir(), FILE);
        if (!file.exists()) return;
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = reader.readLine()) != null) {
                LINES.add(line);
                while (LINES.size() > KEEP) LINES.removeFirst();
            }
        } catch (Throwable ignored) { }
    }

    private static PrintWriter writer;
    private static long written;

    /** The journal file stays open between writes: one open, then one line and one flush per entry. */
    private static void save(String text) {
        if (app == null) return;
        try {
            File file = new File(app.getFilesDir(), FILE);
            if (writer == null) {
                file.getParentFile().mkdirs();
                written = file.length();
                writer = new PrintWriter(new FileWriter(file, true));
            }
            if (written > FILE_LIMIT) {
                writer.close();
                try (PrintWriter out = new PrintWriter(new FileWriter(file, false))) {
                    for (String line : LINES) out.println(line);
                    written = 0;
                }
                writer = new PrintWriter(new FileWriter(file, true));
            }
            writer.println(text);
            writer.flush();
            written += text.length() + 1;
        } catch (Throwable ignored) { }
    }
}
