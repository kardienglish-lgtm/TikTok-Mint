package cat.kardinebi;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Counts how often each hook ran and how often it failed. One atomic add per call, and the
 * report is built only when someone asks for it, so the counters cost nothing visible.
 * A hook that was never called says so, instead of looking fine.
 */
final class Hooks {

    private static final ConcurrentHashMap<String, AtomicLong[]> STATS = new ConcurrentHashMap<String, AtomicLong[]>();
    private static final ConcurrentHashMap<String, Long> LAST = new ConcurrentHashMap<String, Long>();

    private Hooks() {}

    /** Records one call of a hook. */
    static void hit(String name) {
        stat(name)[0].incrementAndGet();
        LAST.put(name, System.currentTimeMillis());
    }

    /** Records a failure of a hook and writes its trace to the journal. */
    static void fail(String name, Throwable error) {
        stat(name)[1].incrementAndGet();
        Diary.error(name + " failed", error);
    }

    /** One line: the state of a hook, how many times it ran, and when it ran last. */
    static String status(String name) {
        AtomicLong[] stat = STATS.get(name);
        long calls = stat == null ? 0 : stat[0].get();
        long errors = stat == null ? 0 : stat[1].get();
        Long last = LAST.get(name);
        String state = calls == 0 ? "не вызывался" : errors > 0 ? "ошибок: " + errors : "работает";
        String when = last == null ? "" : ", последний раз " + new SimpleDateFormat("HH:mm:ss", Locale.ROOT).format(new Date(last));
        return name + ": " + state + ", вызовов " + calls + when;
    }

    /** The report for the named hooks, one line each. */
    static String report(String... names) {
        StringBuilder out = new StringBuilder();
        for (String name : names) out.append(status(name)).append('\n');
        return out.toString();
    }

    private static AtomicLong[] stat(String name) {
        AtomicLong[] stat = STATS.get(name);
        if (stat == null) {
            AtomicLong[] fresh = new AtomicLong[] {new AtomicLong(), new AtomicLong()};
            AtomicLong[] raced = STATS.putIfAbsent(name, fresh);
            stat = raced == null ? fresh : raced;
        }
        return stat;
    }
}
