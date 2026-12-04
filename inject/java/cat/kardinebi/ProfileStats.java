package cat.kardinebi;

import android.content.Context;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import java.lang.ref.WeakReference;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * A profile's own numbers, opened by tapping the nickname on any profile.
 *
 * The header components do not carry the user object themselves. The platform
 * view model behind every one of them does -- reached by the two getters the
 * base container declares -- and it answers with the same User the profile is
 * drawing. Everything is read through those getters and fails closed: an
 * unavailable count is left out rather than shown as a zero.
 */
final class ProfileStats {
    private ProfileStats() {}

    private static final Map<String, Method> METHODS = new HashMap<String, Method>();
    /** Marks a header root that already watches its own layout. */
    private static final int WATCHED = 0x7e0f51a2;
    private static final long WIRE_AGAIN = 400L;
    private static final Map<View, Long> wiredAt = new WeakHashMap<View, Long>();
    private static final Map<View, WeakReference<TextView>> found =
            new WeakHashMap<View, WeakReference<TextView>>();

    static void attach(Object component, View view) {
        try {
            if (component == null || view == null) return;
            wire(component, view);
            if (!Boolean.TRUE.equals(view.getTag(WATCHED))) {
                view.setTag(WATCHED, Boolean.TRUE);
                // The header is filled in after it is created and TikTok sets
                // its own listeners as the data lands, so wire it again after
                // every layout -- but not more than twice a second.
                view.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
                    long now = SystemClock.uptimeMillis();
                    synchronized (wiredAt) {
                        Long last = wiredAt.get(v);
                        if (last != null && now - last.longValue() < WIRE_AGAIN) return;
                        wiredAt.put(v, Long.valueOf(now));
                    }
                    wire(component, v);
                });
            }
            view.post(() -> wire(component, view));
        } catch (Throwable error) {
            Diary.note("profile stats: " + error.getClass().getSimpleName());
        }
    }

    private static void wire(Object component, View root) {
        try {
            Object known = user(component);
            TextView nickname = remembered(root);
            if (nickname == null) {
                nickname = nickname(root, known);
                if (nickname != null) {
                    synchronized (found) {
                        found.put(root, new WeakReference<TextView>(nickname));
                    }
                }
            }
            if (nickname == null) return;
            // Wired on every bind: TikTok replaces the listener when it
            // refreshes the header, so a one-time flag would go dead.
            nickname.setClickable(true);
            nickname.setOnClickListener(v -> {
                Object fresh = user(component);
                show(v.getContext(), fresh != null ? fresh : known);
            });
        } catch (Throwable error) {
            Diary.note("profile stats: " + error.getClass().getSimpleName());
        }
    }

    /** The nickname found last time, while it is still the one on screen. */
    private static TextView remembered(View root) {
        synchronized (found) {
            WeakReference<TextView> reference = found.get(root);
            TextView text = reference == null ? null : reference.get();
            if (text == null || !text.isAttachedToWindow()) return null;
            return text.getRootView() == root.getRootView() ? text : null;
        }
    }

    /**
     * The nickname inside this component: by the name TikTok gives it, or by
     * the words it is showing. Only this header is searched, never the whole
     * screen, so a suggested account elsewhere cannot be picked up.
     *
     * The name is read even when the text is still empty: the header binds
     * long after it is created, and the listener has to be there before the
     * first tap, not after the first refresh.
     */
    private static TextView nickname(View root, Object user) {
        String wanted = NativeRead.string(NativeRead.get(user, "getNickname")).trim();
        TextView best = null;
        int bestScore = -1;
        ArrayDeque<View> queue = new ArrayDeque<View>();
        queue.add(root);
        int visited = 0;
        while (!queue.isEmpty() && visited++ < 500) {
            View view = queue.removeFirst();
            if (view instanceof TextView) {
                TextView text = (TextView) view;
                CharSequence chars = text.getText();
                String value = chars == null ? "" : chars.toString().trim();
                String name = Names.of(view);
                String lower = name == null ? "" : name.toLowerCase(Locale.ROOT);
                boolean named = lower.contains("nickname") || lower.contains("user_name");
                boolean byId = lower.contains("unique_id");
                if (named || byId) {
                    int score = named ? 4 : 1;
                    if (value.length() > 0) score += 2;
                    if (wanted.length() > 0 && value.equals(wanted)) score += 8;
                    if (lower.contains("enlarge")) score -= 3;
                    if (view.isShown()) score += 2;
                    if (view.getWidth() > 0) score += 1;
                    if (score > bestScore) {
                        bestScore = score;
                        best = text;
                    }
                }
            }
            if (view instanceof ViewGroup) {
                ViewGroup group = (ViewGroup) view;
                int count = Math.min(group.getChildCount(), 120);
                for (int i = 0; i < count; i++) {
                    View child = group.getChildAt(i);
                    if (child != null) queue.addLast(child);
                }
            }
        }
        return best;
    }

    /** The User behind the profile component, or null when this build moved it. */
    private static Object user(Object component) {
        Object model = call(component, "uq");
        Object user = call(model, "e33");
        if (user == null) user = NativeRead.get(model, "getUser");
        if (user == null) user = NativeRead.field(model, "user");
        return user;
    }

    private static Object call(Object target, String name) {
        if (target == null) return null;
        String key = target.getClass().getName() + "#" + name;
        try {
            Method method;
            synchronized (METHODS) { method = METHODS.get(key); }
            if (method == null) {
                try {
                    method = target.getClass().getMethod(name);
                } catch (NoSuchMethodException missing) {
                    method = null;
                }
                if (method == null) {
                    for (Class<?> type = target.getClass(); type != null; type = type.getSuperclass()) {
                        try {
                            method = type.getDeclaredMethod(name);
                            break;
                        } catch (NoSuchMethodException ignored) {
                        }
                    }
                }
                if (method == null) return null;
                method.setAccessible(true);
                synchronized (METHODS) {
                    if (METHODS.size() < 64) METHODS.put(key, method);
                }
            }
            return method.invoke(target);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static void show(Context context, Object user) {
        try {
            if (user == null) {
                Screen.say(Text.PROFILE_STATS_NONE);
                return;
            }
            Skin skin = Skin.material3(context);
            Panel panel = Panel.with(context, skin, Text.PROFILE_STATS);

            String nickname = NativeRead.string(NativeRead.get(user, "getNickname"));
            String username = NativeRead.string(NativeRead.get(user, "getUniqueId"));
            String shown = nickname.length() > 0 ? nickname
                    : username.length() > 0 ? "@" + username : null;
            if (shown != null) panel.subtitle(shown);

            panel.section(Text.PROFILE_STATS_NUMBERS);
            long followers = NativeRead.number(NativeRead.get(user, "getFollowerCount"));
            long following = NativeRead.number(NativeRead.get(user, "getFollowingCount"));
            long likes = NativeRead.number(NativeRead.get(user, "getTotalFavorited"));
            long videos = NativeRead.number(NativeRead.get(user, "getAwemeCount"));
            if (followers > 0) panel.info("people", count(followers),
                    Text.PROFILE_STATS_FOLLOWERS, null);
            if (following > 0) panel.info("group", count(following),
                    Text.PROFILE_STATS_FOLLOWING, null);
            if (likes > 0) panel.info("favorite", count(likes),
                    Text.PROFILE_STATS_LIKES, null);
            if (videos > 0) panel.info("play_circle", count(videos),
                    Text.PROFILE_STATS_VIDEOS, null);

            long registered = NativeRead.number(NativeRead.get(user, "getRegisterTime"));
            if (registered <= 0) registered = NativeRead.number(NativeRead.get(user, "getCreateTime"));
            String joined = registered > 0 ? DateInfo.day(registered) : Text.PROFILE_STATS_UNKNOWN;

            panel.section(Text.PROFILE_STATS_ACCOUNT);
            panel.info("calendar_month", joined, Text.PROFILE_STATS_CREATED, null);
            if (username.length() > 0) panel.info("tag", "@" + username,
                    Text.PROFILE_STATS_USERNAME, null);
            String uid = NativeRead.string(NativeRead.get(user, "getUid"));
            if (uid.length() > 0) panel.info("fingerprint", uid,
                    Text.PROFILE_STATS_UID, null);

            panel.quiet(Text.CLOSE, null).show();
        } catch (Throwable error) {
            Diary.note("profile stats: " + error.getClass().getSimpleName());
        }
    }

    /** Grouped by three so a count is read, not guessed. */
    private static String count(long value) {
        String digits = Long.toString(Math.max(0, value));
        StringBuilder out = new StringBuilder(digits.length() + digits.length() / 3);
        for (int i = 0; i < digits.length(); i++) {
            if (i > 0 && (digits.length() - i) % 3 == 0) out.append('\u00A0');
            out.append(digits.charAt(i));
        }
        return out.toString();
    }
}
