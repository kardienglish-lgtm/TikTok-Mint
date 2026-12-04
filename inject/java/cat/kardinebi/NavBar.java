package cat.kardinebi;

import android.app.Activity;
import android.content.Context;
import android.graphics.LinearGradient;
import android.graphics.Shader;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.animation.PathInterpolator;
import android.widget.ImageView;
import android.widget.TextView;

import java.lang.ref.WeakReference;
import java.util.Locale;
import java.util.WeakHashMap;

/**
 * A Material You 3-inspired floating navigation surface: a softly rounded
 * rectangle with the selected tab opening into a tinted pill beside its icon.
 *
 * TikTok's bar is not replaced. Its tabs stay where they are and go on doing
 * everything they do -- the double tap that refreshes the feed, the hold that
 * switches accounts, the hold the mod adds to the inbox. What changes is what
 * is seen: the bar draws this over itself, its own tabs are clipped down to
 * nothing, and the strip of colour it lay on is put away for as long as the
 * capsule is worn, so the capsule floats on whatever is behind the bar. And
 * because a tab that is open is wider than one that is not, each of
 * TikTok's tabs is moved and stretched, out of sight, to lie under the place
 * its icon is drawn, so a touch lands on the tab it looks like it lands on.
 *
 * Nothing here is known by a name of TikTok's. The bar is the row of equal,
 * clickable groups at the bottom of the screen with one of them selected; a
 * tab's name, its number and its dot are read off the views TikTok puts in
 * it, in whatever language they are in. The first tab is home, the last is
 * the profile, the one before it the inbox and the one in the middle with no
 * name is the button that makes a video. A tab that is none of those keeps
 * the icon TikTok gave it.
 */
final class NavBar {

    private NavBar() {}

    static final String KEY = "nav_capsule";
    /** Whether the bar stays in sight, dimmed like the rest, while the screen saver is on. */
    static final String KEY_KEEP = "nav_keep_dimmed";
    /** How long a touch where the bar was brings it back for. */
    private static final long PEEK = 5000L;
    private static final int SWIPE_WIRED = 0x4D61725A;
    private static final float SWIPE_THRESHOLD_DP = 48f;

    /** Settings read during drawing are cached; setters below keep the cache coherent. */
    private static volatile Boolean enabledSetting;
    private static volatile Boolean keptSetting;

    static boolean isKept() {
        Boolean known = keptSetting;
        if (known != null) return known.booleanValue();
        SharedPreferences prefs = prefs();
        if (prefs == null) return false;
        boolean value = prefs.getBoolean(KEY_KEEP, false);
        keptSetting = Boolean.valueOf(value);
        return value;
    }

    static void setKept(boolean kept) {
        keptSetting = Boolean.valueOf(kept);
        SharedPreferences prefs = prefs();
        if (prefs != null) prefs.edit().putBoolean(KEY_KEEP, kept).apply();
    }

    private static final int HOME = 0, FRIENDS = 1, CREATE = 2, INBOX = 3, PROFILE = 4, OTHER = 5;
    private static final String[] FRIEND_WORDS = {"друзья", "friends", "друзі"};

    // Google's Material Symbols, the rounded set, as they are published: a
    // square of 960 with its top at -960. These are deliberately not the four
    // TikTok draws: a cottage, three friends, two chat bubbles, and a person
    // in a circle.
    private static final String HOME_ON = "M160-200v-295l-40 31q-14 10-30 8t-26-16q-10-14-8-30t15-26l89-68v-84q0-17 11.5-28.5T200-720q17 0 28.5 11.5T240-680v23l191-146q11-8 23.5-12t25.5-4q13 0 25.5 4t23.5 12l360 275q13 10 15 26t-8 30q-10 13-26 15t-29-8l-41-30v295q0 33-23.5 56.5T720-120H540q-8 0-14-6t-6-14v-180q0-17-11.5-28.5T480-360q-17 0-28.5 11.5T440-320v180q0 8-6 14t-14 6H240q-33 0-56.5-23.5T160-200Zm52-560q-23 0-35.5-19t-1.5-39q17-29 44.5-45.5T280-880q11 0 21-5.5t15-15.5q5-9 13.5-14t19.5-5q23 0 35 19t1 39q-17 29-44.5 45.5T280-800q-11 0-21 5t-15 16q-5 9-13 14t-19 5Z";
    private static final String HOME_OFF = "M160-200v-295l-40 31q-14 10-30 8t-26-16q-10-14-8-30t15-26l89-68v-84q0-17 11.5-28.5T200-720q17 0 28.5 11.5T240-680v23l191-146q22-17 49-17t49 17l360 275q13 10 15 26t-8 30q-10 13-26 15t-29-8l-41-30v295q0 33-23.5 56.5T720-120H240q-33 0-56.5-23.5T160-200Zm80 0h200v-120q0-17 11.5-28.5T480-360q17 0 28.5 11.5T520-320v120h200v-356L480-739 240-556v356Zm0 0h480-480Zm-28-560q-23 0-35.5-19t-1.5-39q17-29 44.5-45.5T280-880q11 0 21-5.5t15-15.5q5-9 13.5-14t19.5-5q23 0 35 19t1 39q-17 29-44.5 45.5T280-800q-11 0-21 5t-15 16q-5 9-13 14t-19 5Z";
    private static final String FRIENDS_ON = "M40-200v-120q0-34 23.5-57t56.5-23h131q20 0 38 10t29 27q29 39 71.5 61t90.5 22q49 0 91.5-22t70.5-61q13-17 30.5-27t36.5-10h131q34 0 57 23t23 57v120q0 17-11.5 28.5T880-160H680q-17 0-28.5-11.5T640-200v-51q-35 25-75.5 38T480-200q-43 0-84-13.5T320-252v52q0 17-11.5 28.5T280-160H80q-17 0-28.5-11.5T40-200Zm440-120q-38 0-72-17.5T351-386q-17-25-42.5-39.5T253-440q22-37 93-58.5T480-520q63 0 134 21.5t93 58.5q-29 0-55 14.5T609-386q-22 32-56 49t-73 17ZM160-440q-50 0-85-35t-35-85q0-51 35-85.5t85-34.5q51 0 85.5 34.5T280-560q0 50-34.5 85T160-440Zm640 0q-50 0-85-35t-35-85q0-51 35-85.5t85-34.5q51 0 85.5 34.5T920-560q0 50-34.5 85T800-440ZM480-560q-50 0-85-35t-35-85q0-51 35-85.5t85-34.5q51 0 85.5 34.5T600-680q0 50-34.5 85T480-560Z";
    private static final String FRIENDS_OFF = "M40-200v-120q0-34 23.5-57t56.5-23h131q20 0 38 10t29 27q29 39 71.5 61t90.5 22q49 0 91.5-22t70.5-61q13-17 30.5-27t36.5-10h131q34 0 57 23t23 57v120q0 17-11.5 28.5T880-160H680q-17 0-28.5-11.5T640-200v-51q-35 25-75.5 38T480-200q-43 0-84-13.5T320-252v52q0 17-11.5 28.5T280-160H80q-17 0-28.5-11.5T40-200Zm440-120q-38 0-72-17.5T351-386q-17-25-42.5-39.5T253-440q22-37 93-58.5T480-520q63 0 134 21.5t93 58.5q-29 0-55 14.5T609-386q-22 32-56 49t-73 17ZM160-440q-50 0-85-35t-35-85q0-51 35-85.5t85-34.5q51 0 85.5 34.5T280-560q0 50-34.5 85T160-440Zm640 0q-50 0-85-35t-35-85q0-51 35-85.5t85-34.5q51 0 85.5 34.5T920-560q0 50-34.5 85T800-440ZM480-560q-50 0-85-35t-35-85q0-51 35-85.5t85-34.5q51 0 85.5 34.5T600-680q0 50-34.5 85T480-560Z";
    private static final String INBOX_ON = "M840-136q-8 0-15-3t-13-9l-92-92H320q-33 0-56.5-23.5T240-320v-40h440q33 0 56.5-23.5T760-440v-280h40q33 0 56.5 23.5T880-640v463q0 18-12 29.5T840-136ZM120-336q-16 0-28-11.5T80-377v-423q0-33 23.5-56.5T160-880h440q33 0 56.5 23.5T680-800v280q0 33-23.5 56.5T600-440H240l-92 92q-6 6-13 9t-15 3Z";
    private static final String INBOX_OFF = "M840-136q-8 0-15-3t-13-9l-92-92H320q-33 0-56.5-23.5T240-320v-40h440q33 0 56.5-23.5T760-440v-280h40q33 0 56.5 23.5T880-640v463q0 18-12 29.5T840-136ZM160-473l47-47h393v-280H160v327Zm-40 137q-16 0-28-11.5T80-377v-423q0-33 23.5-56.5T160-880h440q33 0 56.5 23.5T680-800v280q0 33-23.5 56.5T600-440H240l-92 92q-6 6-13 9t-15 3Zm40-184v-280 280Z";
    private static final String PROFILE_ON = "M234-276q51-39 114-61.5T480-360q69 0 132 22.5T726-276q35-41 54.5-93T800-480q0-133-93.5-226.5T480-800q-133 0-226.5 93.5T160-480q0 59 19.5 111t54.5 93Zm146.5-204.5Q340-521 340-580t40.5-99.5Q421-720 480-720t99.5 40.5Q620-639 620-580t-40.5 99.5Q539-440 480-440t-99.5-40.5ZM480-80q-83 0-156-31.5T197-197q-54-54-85.5-127T80-480q0-83 31.5-156T197-763q54-54 127-85.5T480-880q83 0 156 31.5T763-763q54 54 85.5 127T880-480q0 83-31.5 156T763-197q-54 54-127 85.5T480-80Z";
    private static final String PROFILE_OFF = "M234-276q51-39 114-61.5T480-360q69 0 132 22.5T726-276q35-41 54.5-93T800-480q0-133-93.5-226.5T480-800q-133 0-226.5 93.5T160-480q0 59 19.5 111t54.5 93Zm146.5-204.5Q340-521 340-580t40.5-99.5Q421-720 480-720t99.5 40.5Q620-639 620-580t-40.5 99.5Q539-440 480-440t-99.5-40.5ZM480-80q-83 0-156-31.5T197-197q-54-54-85.5-127T80-480q0-83 31.5-156T197-763q54-54 127-85.5T480-880q83 0 156 31.5T763-763q54 54 85.5 127T880-480q0 83-31.5 156T763-197q-54 54-127 85.5T480-80Zm100-95.5q47-15.5 86-44.5-39-29-86-44.5T480-280q-53 0-100 15.5T294-220q39 29 86 44.5T480-160q53 0 100-15.5ZM523-537q17-17 17-43t-17-43q-17-17-43-17t-43 17q-17 17-17 43t17 43q17 17 43 17t43-17Zm-43-43Zm0 360Z";
    /** The icon of each kind of tab, open and not. */
    private static final String[][] OUTLINES = {
            {HOME_OFF, HOME_ON}, {FRIENDS_OFF, FRIENDS_ON}, null, {INBOX_OFF, INBOX_ON}, {PROFILE_OFF, PROFILE_ON}, null};
    private static final Path[][] DRAWN = new Path[OUTLINES.length][2];

    /** How long a tab takes to open, in milliseconds. */
    private static final long OPENING = 350L;
    /** How often the colour under the bar is looked at again. */
    private static final long LOOK_AGAIN = 400L;
    /** The hierarchy almost never changes; avoid walking it at every display frame. */
    private static final long STRUCTURE_EVERY = 400L;
    private static final int TRIES = 20;
    private static final long BETWEEN = 600L;

    // -------------------------------------------------------------- the switch

    static boolean isEnabled() {
        if (Version.LITE) return false;
        Boolean known = enabledSetting;
        if (known != null) return known.booleanValue();
        SharedPreferences prefs = prefs();
        // A null context can mean startup is still in progress; don't cache that guess.
        if (prefs == null) return false;
        boolean value = prefs.getBoolean(KEY, false);
        enabledSetting = Boolean.valueOf(value);
        return value;
    }

    /**
     * The create square: the chosen Material 3 shape in one solid colour, the accent,
     * with a plus whose colour is the contrast of the accent: white on dark, near black on bright.
     */
    static void drawCreateFace(Canvas canvas, Path path, Paint fill, Paint line, int kind,
                               int base, float half, float press) {
        float pressed = Math.max(0f, press);
        float grow = 1f + 0.14f * pressed;
        canvas.save();
        canvas.rotate(45f * pressed);
        canvas.scale(grow, grow);
        path.reset();
        Expressive.shape(path, kind, 0f, 0f, half, 0.9f, 0f);
        fill.setColor(base);
        canvas.drawPath(path, fill);
        float unit = half / 17.5f;
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(2.8f * unit);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setColor(bright(base) < 0.5f ? 0xFFFFFFFF : 0xFF161823);
        canvas.drawLine(-6f * unit, 0f, 6f * unit, 0f, line);
        canvas.drawLine(0f, -6f * unit, 0f, 6f * unit, line);
        line.setStrokeCap(Paint.Cap.BUTT);
        line.setStyle(Paint.Style.FILL);
        canvas.restore();
    }

    /** Which Expressive shape the create action wears. The first one is the old clover. */
    static final String KEY_CREATE_SHAPE = "nav_create_shape";
    static final String[] CREATE_SHAPE_NAMES = {
            "Печенье с 9 лепестками", "Клевер", "Солнце", "Цветок с 6 лепестками",
            "Взрыв с 12 лепестками", "Пятиугольник", "Арка", "Печенье с 7 лепестками"};
    private static volatile int createShapeCache = -1;

    static int createShape() {
        int known = createShapeCache;
        if (known >= 0) return known;
        int kind = Expressive.CLOVER4;
        try {
            Context context = Kardinebi.context();
            if (context != null) {
                kind = context.getSharedPreferences(Kardinebi.PREFS, Context.MODE_PRIVATE)
                        .getInt(KEY_CREATE_SHAPE, Expressive.CLOVER4);
            }
        } catch (Throwable ignored) { }
        createShapeCache = kind;
        return kind;
    }

    static void setCreateShape(Context context, int kind) {
        createShapeCache = kind;
        try {
            context.getSharedPreferences(Kardinebi.PREFS, Context.MODE_PRIVATE).edit()
                    .putInt(KEY_CREATE_SHAPE, kind).apply();
        } catch (Throwable ignored) { }
    }

    static void setEnabled(boolean on) {
        enabledSetting = Boolean.valueOf(on);
        SharedPreferences prefs = prefs();
        if (prefs != null) prefs.edit().putBoolean(KEY, on).apply();
    }

    private static SharedPreferences prefs() {
        Context context = Kardinebi.context();
        if (context == null) return null;
        try {
            return context.getSharedPreferences(Kardinebi.PREFS, Context.MODE_PRIVATE);
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** Whether this is a bar the capsule is on, and so one whose background is not to be put back. */
    static boolean wears(View view) {
        Capsule capsule = BARS.get(view);
        return capsule != null && capsule.worn;
    }

    // ----------------------------------------------------------- finding the bar

    private static final WeakHashMap<View, Capsule> BARS = new WeakHashMap<View, Capsule>();
    /** Original host heights, so toggling the design off restores TikTok's exact layout. */
    private static final WeakHashMap<View, Integer> ORIGINAL_HEIGHTS = new WeakHashMap<View, Integer>();
    private static WeakReference<ViewTreeObserver> watched = new WeakReference<ViewTreeObserver>(null);
    private static WeakReference<View> screen = new WeakReference<View>(null);
    private static long looked;

    private static final ViewTreeObserver.OnPreDrawListener EVERY_FRAME = () -> {
        try {
            boolean on = isEnabled(), any = false;
            for (java.util.Map.Entry<View, Capsule> entry : BARS.entrySet()) {
                View bar = entry.getKey();
                if (bar == null || !bar.isAttachedToWindow()) continue;
                any = true;
                if (on) entry.getValue().settle((ViewGroup) bar);
                else entry.getValue().leave((ViewGroup) bar);
            }
            // TikTok builds the bar again now and then without the screen changing
            View root = screen.get();
            long now = SystemClock.uptimeMillis();
            if (on && !any && root != null && now - looked > 2000L) {
                looked = now;
                look(root, TRIES);
            }
        } catch (Throwable ignored) {
            // a bar taken apart in the middle of a frame is looked at again on the next
        }
        return true;
    };

    /** A screen came up. The bar is put together after it, so it is looked for more than once. */
    static void attach(Activity activity) {
        try {
            if (isEnabled()) look(activity.getWindow().getDecorView(), 0);
        } catch (Throwable error) {
            Diary.detail("nav bar: " + error);
        }
    }

    private static void look(final View root, final int attempt) {
        try {
            ViewGroup bar = find(root, root, 0);
            if (bar != null) {
                if (!BARS.containsKey(bar)) {
                    BARS.put(bar, new Capsule(bar.getResources().getDisplayMetrics().density));
                    Diary.detail("nav bar: " + bar.getChildCount() + " tabs");
                }
                screen = new WeakReference<View>(root);
                ViewTreeObserver next = root.getViewTreeObserver(), old = watched.get();
                if (next != old && next.isAlive()) {
                    if (old != null && old.isAlive()) old.removeOnPreDrawListener(EVERY_FRAME);
                    next.addOnPreDrawListener(EVERY_FRAME);
                    watched = new WeakReference<ViewTreeObserver>(next);
                }
                bar.invalidate();
            } else if (attempt < TRIES) {
                // No asking whether the window is up: on a cold start it is not
                // yet when the screen says it has come, and a wait posted to a
                // view is kept until it is.
                root.postDelayed(() -> look(root, attempt + 1), BETWEEN);
            }
        } catch (Throwable error) {
            Diary.detail("nav bar: " + error);
        }
    }

    private static ViewGroup find(View view, View root, int depth) {
        if (!(view instanceof ViewGroup) || depth > 30 || view.getVisibility() != View.VISIBLE) return null;
        ViewGroup group = (ViewGroup) view;
        if (isBar(group, root)) return group;
        for (int i = 0; i < group.getChildCount(); i++) {
            ViewGroup found = find(group.getChildAt(i), root, depth + 1);
            if (found != null) return found;
        }
        return null;
    }

    /** A row of equal clickable groups across the bottom of the screen, one of them selected. */
    private static boolean isBar(ViewGroup group, View root) {
        int wide = group.getWidth(), tall = group.getHeight();
        if (tall <= 0 || wide < root.getWidth() * 0.9f || tall > root.getHeight() * 0.15f) return false;
        int[] at = new int[2], origin = new int[2];
        group.getLocationOnScreen(at);
        root.getLocationOnScreen(origin);
        if (at[1] - origin[1] < root.getHeight() * 0.8f) return false;
        int tabs = 0, named = 0, selected = 0, width = -1;
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if (child.getVisibility() != View.VISIBLE) continue;
            if (!(child instanceof ViewGroup) || !child.isClickable()) return false;
            if (width < 0) width = child.getWidth();
            else if (Math.abs(child.getWidth() - width) > 2) return false;
            tabs++;
            if (name((ViewGroup) child) != null) named++;
            if (child.isSelected()) selected++;
        }
        return tabs >= 3 && tabs <= 6 && named >= 2 && selected == 1 && width > 0;
    }

    // ------------------------------------------------------- reading a tab

    /** What a tab is called: the first text in it that is not a number. */
    private static String name(ViewGroup tab) {
        for (int i = 0; i < tab.getChildCount(); i++) {
            View child = tab.getChildAt(i);
            if (!(child instanceof TextView)) continue;
            CharSequence text = ((TextView) child).getText();
            if (text == null || text.length() == 0 || text.length() > 24) continue;
            if (TabCount.of(text) == 0) return text.toString();
        }
        return null;
    }

    private static TextView nameView(ViewGroup tab) {
        for (int i = 0; i < tab.getChildCount(); i++) {
            View child = tab.getChildAt(i);
            if (!(child instanceof TextView)) continue;
            CharSequence text = ((TextView) child).getText();
            if (text != null && text.length() > 0 && TabCount.of(text) == 0) return (TextView) child;
        }
        return null;
    }

    /** The number on a tab, while it is one that is being shown. */
    private static String count(ViewGroup tab) {
        for (int i = 0; i < tab.getChildCount(); i++) {
            View child = tab.getChildAt(i);
            if (!(child instanceof TextView) || child.getVisibility() != View.VISIBLE) continue;
            if (child.getAlpha() < 0.05f || child.getWidth() == 0) continue;
            CharSequence text = ((TextView) child).getText();
            if (TabCount.of(text) > 0) return text.toString().trim();
        }
        return null;
    }

    /** The small dot TikTok puts on a tab for something new that has no number. */
    private static boolean dot(ViewGroup tab, float unit) {
        for (int i = 1; i < tab.getChildCount(); i++) {
            View child = tab.getChildAt(i);
            if (!(child instanceof ImageView) || child.getVisibility() != View.VISIBLE) continue;
            if (child.getAlpha() < 0.05f) continue;
            if (child.getWidth() > 0 && child.getWidth() <= 16 * unit && child.getHeight() <= 16 * unit) return true;
        }
        return false;
    }

    private static int kind(ViewGroup tab, int index, int count) {
        String name = name(tab);
        if (name == null && count % 2 == 1 && index == count / 2) return CREATE;
        if (index == 0) return HOME;
        if (index == count - 1) return PROFILE;
        if (index == count - 2 && count >= 4) return INBOX;
        if (name != null) {
            String said = name.trim().toLowerCase(Locale.ROOT);
            for (String word : FRIEND_WORDS) if (word.equals(said)) return FRIENDS;
        }
        return OTHER;
    }

    /** The labels requested for this fork; the centre create action intentionally has no word. */
    private static String requestedLabel(int kind) {
        switch (kind) {
            case HOME: return "Дом";
            case FRIENDS: return "Друзья";
            case INBOX: return "Сообщения";
            case PROFILE: return "Вы";
            default: return null;
        }
    }

    private static volatile Bitmap portrait;
    private static volatile String portraitOf;
    private static String asked;
    private static long askedAt;

    /**
     * The signed-in person's avatar, small. TikTok's own address for it, which
     * the mod remembers from the profile; fetched once, away from the main
     * thread, and again when the address changes. Null until it is here.
     */
    private static Bitmap face(final View bar) {
        final String address = Account.profileAvatar();
        if (address == null || !address.startsWith("https://")) return null;
        if (address.equals(portraitOf)) return portrait;
        long now = SystemClock.uptimeMillis();
        if (address.equals(asked) && now - askedAt < 60000L) return portrait;
        asked = address;
        askedAt = now;
        Net.away("nav avatar", () -> {
            try {
                byte[] raw = Net.bytes(address);
                if (raw == null) return;
                android.graphics.BitmapFactory.Options how = new android.graphics.BitmapFactory.Options();
                how.inJustDecodeBounds = true;
                android.graphics.BitmapFactory.decodeByteArray(raw, 0, raw.length, how);
                how.inSampleSize = 1;
                while (Math.max(how.outWidth, how.outHeight) / how.inSampleSize > 256) how.inSampleSize *= 2;
                how.inJustDecodeBounds = false;
                Bitmap decoded = android.graphics.BitmapFactory.decodeByteArray(raw, 0, raw.length, how);
                if (decoded == null) return;
                portrait = decoded;
                portraitOf = address;
                bar.postInvalidate();
            } catch (Throwable error) {
                Diary.detail("nav bar: avatar: " + error);
            }
        });
        return portrait;
    }

    private static Path outline(int kind, boolean open) {
        if (OUTLINES[kind] == null) return null;
        Path known = DRAWN[kind][open ? 1 : 0];
        if (known != null) return known;
        final Path path = new Path();
        NavPlan.trace(OUTLINES[kind][open ? 1 : 0], new NavPlan.Pen() {
            @Override public void move(float x, float y) { path.moveTo(x, y); }
            @Override public void line(float x, float y) { path.lineTo(x, y); }
            @Override public void curve(float x1, float y1, float x2, float y2, float x, float y) {
                path.cubicTo(x1, y1, x2, y2, x, y);
            }
            @Override public void close() { path.close(); }
        });
        DRAWN[kind][open ? 1 : 0] = path;
        return path;
    }

    // ----------------------------------------------------------- one tab, drawn

    /**
     * A damped spring stepped by the frame clock: it overshoots a little and
     * settles, which is what makes the Expressive motion feel alive. Cheap: a
     * few multiplications per step, no animator objects.
     */
    static final class Spring {
        float value, speed;
        long at;

        void reset() { speed = 0f; at = 0L; }

        /** Moves one frame towards target; true while it is still moving. */
        boolean step(float target, long now, float stiffness, float damping) {
            float dt = at == 0L ? 0f : Math.min(0.034f, (now - at) / 1000f);
            at = now;
            if (dt > 0f) {
                float c = 2f * damping * (float) Math.sqrt(stiffness);
                speed += (stiffness * (target - value) - c * speed) * dt;
                value += speed * dt;
            }
            if (Math.abs(target - value) < 0.002f && Math.abs(speed) < 0.02f) {
                value = target;
                reset();
                return false;
            }
            return true;
        }
    }

    /** The open spring: a touch of overshoot, so the pill settles rather than stops. */
    private static final float OPEN_STIFFNESS = 340f, OPEN_DAMPING = 0.66f;
    /** The badge and the create press are snappier. */
    private static final float POP_STIFFNESS = 620f, POP_DAMPING = 0.5f;

    private static final class Tab {
        /** Springs: the opening, the number's bump, and the create press. */
        final Spring openSpring = new Spring(), bump = new Spring(), press = new Spring();
        boolean wasPressed;
        ViewGroup view;
        int kind;
        String name;
        float nameWide;
        String count;
        boolean dot;
        /** How far open it is, nought to one, and where that is heading. */
        float open, from, to;
        long since;
        /** How faint the screen saver has made it. */
        float shown = 1f;
        float left, right;
        float swipeDownX, swipeDownY;
    }

    // ----------------------------------------------------------- the capsule

    private static final class Capsule extends Drawable {
        private final float unit;
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint words = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        private final Paint small = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        private final RectF box = new RectF(), body = new RectF();
        private final Path expressive = new Path();
        private final android.graphics.Rect NOTHING = new android.graphics.Rect(-2, -2, -1, -1);
        private final PathInterpolator ease = new PathInterpolator(0.2f, 0f, 0f, 1f);
        private Tab[] tabs = new Tab[0];
        private boolean worn;
        private int ground = Color.BLACK, accent;
        private Drawable sampledFrom;
        private long sampledAt;
        /** Until when the bar is back in sight after a touch where it was. */
        private long peekUntil;
        private boolean listening;
        /** How far out of sight the screen saver has put the bar, nought to one, and where that is heading. */
        private float away, awayFrom, awayTo;
        private long awaySince;
        /** The background TikTok gave the bar, kept while the capsule is worn. */
        private Drawable own;
        private boolean ownKept;
        private Bitmap face;
        private android.graphics.BitmapShader faceShader;
        private final Paint facePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final android.graphics.Matrix faceFit = new android.graphics.Matrix();
        private Bitmap pixel;
        private Canvas pixelCanvas;
        private int wide, tall;
        private long faceAt;
        private final android.graphics.Paint.FontMetrics metrics = new android.graphics.Paint.FontMetrics();
        private float[] openBuf = new float[0], extraBuf = new float[0], edgeBuf = new float[0];

        Capsule(float unit) {
            this.unit = unit;
            line.setStyle(Paint.Style.STROKE);
            words.setTextSize(13f * unit);
            small.setTextSize(10.5f * unit);
            small.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            small.setTextAlign(Paint.Align.CENTER);
        }

        /** Before every frame: what TikTok's bar says now, and whether that is what is drawn. */
        private long readAt;
        private long structureReadAt;
        private boolean animates = true;
        private static final long READ_EVERY = 250L;

        void settle(ViewGroup bar) {
            long now = SystemClock.uptimeMillis();
            boolean checkStructure = tabs.length == 0 || now - structureReadAt >= STRUCTURE_EVERY;
            boolean changed = checkStructure && gather(bar);
            if (checkStructure) structureReadAt = now;
            boolean moving = false;
            boolean read = changed || now - readAt >= READ_EVERY;
            if (read) {
                readAt = now;
                animates = Motion.enabled(bar.getContext());
            }
            boolean animated = animates;
            for (Tab tab : tabs) {
                float target = tab.view.isSelected() ? 1f : 0f;
                if (target != tab.to) {
                    tab.from = tab.open;
                    tab.to = target;
                    tab.since = now;
                }
                if (animated && worn) {
                    tab.openSpring.value = tab.open;
                    if (tab.openSpring.step(tab.to, now, OPEN_STIFFNESS, OPEN_DAMPING)) moving = true;
                    tab.open = tab.openSpring.value;
                } else {
                    tab.openSpring.reset();
                    tab.open = tab.to;
                }
                if (tab.open != tab.to) changed = true;
                // What a tab says is read four times a second rather than on
                // every frame: each reading walks the tab and makes a string or
                // two, and at 120 frames a second that was thousands of them a
                // second for words that change a few times a day.
                if (!read) {
                    float shown = Math.max(0f, Math.min(1f, tab.view.getAlpha()));
                    if (Math.abs(shown - tab.shown) > 0.004f) {
                        tab.shown = shown;
                        changed = true;
                    }
                    continue;
                }
                String name = requestedLabel(tab.kind);
                if (name == null && tab.kind != CREATE) name = name(tab.view);
                if (name == null && tab.kind != CREATE) {
                    CharSequence said = tab.view.getContentDescription();
                    if (said != null && said.length() > 0 && said.length() <= 24) name = said.toString();
                }
                if (name == null ? tab.name != null : !name.equals(tab.name)) {
                    tab.name = name;
                    TextView from = nameView(tab.view);
                    words.setTypeface(from != null && from.getTypeface() != null ? from.getTypeface()
                            : Typeface.create("sans-serif-medium", Typeface.NORMAL));
                    tab.nameWide = name == null ? 0f : words.measureText(name);
                    changed = true;
                }
                String count = count(tab.view);
                if (count == null ? tab.count != null : !count.equals(tab.count)) {
                    // a number that changes gets a small pop; the first one arriving is quiet
                    if (tab.count != null && count != null) {
                        tab.bump.value = 1f;
                        tab.bump.reset();
                    }
                    tab.count = count;
                    changed = true;
                }
                if (tab.bump.value != 0f) {
                    if (tab.bump.step(0f, now, POP_STIFFNESS, POP_DAMPING)) moving = true;
                    changed = true;
                }
                // the create action: pressed, it spins and grows once, then settles back
                if (tab.kind == CREATE && tab.view != null) {
                    boolean pressed = tab.view.isPressed();
                    if (pressed && !tab.wasPressed) {
                        tab.press.value = 1f;
                        tab.press.reset();
                    }
                    tab.wasPressed = pressed;
                    if (tab.press.value != 0f) {
                        if (tab.press.step(0f, now, POP_STIFFNESS, POP_DAMPING)) moving = true;
                        changed = true;
                    }
                }
                boolean dot = count == null && dot(tab.view, unit);
                if (dot != tab.dot) {
                    tab.dot = dot;
                    changed = true;
                }
                float shown = Math.max(0f, Math.min(1f, tab.view.getAlpha()));
                if (Math.abs(shown - tab.shown) > 0.004f) {
                    tab.shown = shown;
                    changed = true;
                }
            }
            // With the screen saver's eye shut the bar is not dimmed like the
            // rest: it goes altogether, and cannot be touched where it was.
            boolean dimmed = false;
            for (Tab tab : tabs) if (tab.shown < 0.99f) dimmed = true;
            // ...unless it is kept, or the place it was has just been touched
            float out = dimmed && Dim.isEnabled() && !isKept() && now >= peekUntil ? 1f : 0f;
            if (!listening) {
                listening = true;
                bar.setOnTouchListener((touched, event) -> {
                    // its tabs are off the screen while it is away, so a touch
                    // where it was comes here: it brings the bar back for a while
                    if (awayTo < 1f || event.getActionMasked() != android.view.MotionEvent.ACTION_DOWN) return false;
                    peekUntil = SystemClock.uptimeMillis() + PEEK;
                    touched.invalidate();
                    touched.postDelayed(touched::invalidate, PEEK + 50L);
                    return true;
                });
            }
            if (out != awayTo) {
                awayFrom = away;
                awayTo = out;
                awaySince = now;
            }
            if (away != awayTo) {
                float passed = animated && worn ? (now - awaySince) / 200f : 1f;
                away = passed >= 1f ? awayTo : awayFrom + (awayTo - awayFrom) * Math.max(0f, passed);
                changed = true;
                if (away != awayTo) moving = true;
            }
            // whatever TikTok or the theme has painted behind the tabs since the last frame is put away
            Drawable painted = bar.getBackground();
            if (painted != null) {
                own = painted;
                ownKept = true;
                bar.setBackground(null);
                changed = true;
            }
            Bitmap picture = face;
            if (now - faceAt >= 500L) {
                faceAt = now;
                picture = face(bar);
            }
            if (picture != face) {
                face = picture;
                faceShader = picture == null ? null : new android.graphics.BitmapShader(picture,
                        android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP);
                changed = true;
            }
            int under = under(bar, now), tint = Accent.colour();
            if (under != ground || tint != accent) {
                ground = under;
                accent = tint;
                changed = true;
            }
            if (bar.getWidth() != wide || bar.getHeight() != tall) {
                wide = bar.getWidth();
                tall = bar.getHeight();
                setBounds(0, 0, wide, tall);
                changed = true;
            }
            if (!worn) {
                expandHost(bar);
                bar.getOverlay().add(this);
                worn = true;
                changed = true;
            }
            if (changed) arrange(bar);
            place();
            if (changed || moving) bar.invalidate();
        }

        /** The mod's bar was switched off: TikTok's is given back as it was. */
        void leave(ViewGroup bar) {
            if (!worn) return;
            worn = false;
            bar.getOverlay().remove(this);
            for (Tab tab : tabs) {
                release(tab.view);
                if (tab.view != null && Boolean.TRUE.equals(tab.view.getTag(SWIPE_WIRED))) {
                    tab.view.setOnTouchListener(null);
                    tab.view.setTag(SWIPE_WIRED, null);
                }
            }
            tabs = new Tab[0];
            if (listening) bar.setOnTouchListener(null);
            listening = false;
            restoreHostHeight(bar);
            if (ownKept && bar.getBackground() == null) bar.setBackground(own);
            own = null;
            ownKept = false;
            sampledFrom = null;
            bar.invalidate();
        }

        private void release(View tab) {
            tab.setTranslationX(0f);
            tab.setScaleX(1f);
            tab.setClipBounds(null);
        }

        /** Increase the actual bottom-row host only once, preserving its original params. */
        private void expandHost(ViewGroup bar) {
            if (ORIGINAL_HEIGHTS.containsKey(bar)) return;
            ViewGroup.LayoutParams params = bar.getLayoutParams();
            if (params == null) return;
            ORIGINAL_HEIGHTS.put(bar, params.height);
            int current = params.height > 0 ? params.height : bar.getHeight();
            if (current <= 0) current = bar.getMeasuredHeight();
            if (current <= 0) return;
            params.height = NavPlan.expandedBarHeight(current, unit);
            bar.setLayoutParams(params);
        }

        /** Restore the exact height mode/value that TikTok originally supplied. */
        private void restoreHostHeight(ViewGroup bar) {
            Integer original = ORIGINAL_HEIGHTS.remove(bar);
            if (original == null) return;
            ViewGroup.LayoutParams params = bar.getLayoutParams();
            if (params == null) return;
            params.height = original;
            bar.setLayoutParams(params);
        }

        /** Swipe to an adjacent tab; taps and the tab's original click handler stay native. */
        private void wireSwipe(Tab tab) {
            if (tab.view == null || Boolean.TRUE.equals(tab.view.getTag(SWIPE_WIRED))) return;
            tab.view.setTag(SWIPE_WIRED, Boolean.TRUE);
            tab.view.setOnTouchListener((view, event) -> {
                int action = event.getActionMasked();
                if (action == android.view.MotionEvent.ACTION_DOWN) {
                    tab.swipeDownX = event.getX();
                    tab.swipeDownY = event.getY();
                    return false;
                }
                if (action != android.view.MotionEvent.ACTION_UP) return false;
                float dx = event.getX() - tab.swipeDownX;
                float dy = event.getY() - tab.swipeDownY;
                float threshold = SWIPE_THRESHOLD_DP * view.getResources().getDisplayMetrics().density;
                if (Math.abs(dx) < threshold || Math.abs(dx) <= Math.abs(dy) * 1.25f) return false;
                int from = -1;
                for (int i = 0; i < tabs.length; i++) if (tabs[i].view == view) { from = i; break; }
                if (from < 0) return false;
                int step = dx < 0f ? 1 : -1;
                int target = from + step;
                while (target >= 0 && target < tabs.length && tabs[target].kind == CREATE) target += step;
                if (target < 0 || target >= tabs.length) return false;
                View targetView = tabs[target].view;
                if (targetView != null && targetView.isShown() && targetView.isEnabled()) {
                    targetView.performClick();
                    view.setPressed(false);
                    view.cancelLongPress();
                    view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
                    return true;
                }
                return false;
            });
        }

        /** The tabs TikTok has in the bar at the moment. True when they are not the ones known. */
        private boolean gather(ViewGroup bar) {
            int count = 0;
            boolean same = true;
            for (int i = 0; i < bar.getChildCount(); i++) {
                View child = bar.getChildAt(i);
                if (child.getVisibility() != View.VISIBLE || !(child instanceof ViewGroup)) continue;
                if (count >= tabs.length || tabs[count].view != child) same = false;
                count++;
            }
            if (same && count == tabs.length) return false;
            for (Tab old : tabs) release(old.view);
            Tab[] next = new Tab[count];
            int at = 0;
            for (int i = 0; i < bar.getChildCount(); i++) {
                View child = bar.getChildAt(i);
                if (child.getVisibility() != View.VISIBLE || !(child instanceof ViewGroup)) continue;
                Tab tab = new Tab();
                tab.view = (ViewGroup) child;
                tab.kind = kind(tab.view, at, count);
                tab.open = tab.from = tab.to = child.isSelected() ? 1f : 0f;
                wireSwipe(tab);
                next[at++] = tab;
            }
            tabs = next;
            return true;
        }

        /**
         * The colour the capsule's own colours are mixed from: whatever is
         * painted under the bar on the page now showing, so that a light
         * page has a light capsule and a dark one a dark, and the black strip
         * TikTok keeps under a video has a dark one whatever the theme.
         *
         * It used to be the colour TikTok gave the bar, and then the colour
         * of the bar's own ancestors; but the bar is not part of the page it
         * is seen over, and both were dark on a light profile.
         */
        private int under(View bar, long now) {
            if (now - sampledAt < LOOK_AGAIN) return ground;
            sampledAt = now;
            return Md3.under(bar) | 0xFF000000;
        }

        /** Where everything goes along the bar, for how far open each tab is now. */
        private void arrange(ViewGroup bar) {
            if (tabs.length == 0) return;
            float top = tabs[0].view.getTop(), bottom = tabs[0].view.getBottom();
            if (bottom <= top) {
                top = 0f;
                bottom = tall;
            }
            // Use the expanded host as well as the child bounds: on some TikTok
            // builds the tab cells keep their old height while the parent grows.
            float room = NavPlan.capsuleHeight(Math.max(bottom - top, tall), unit);
            float middle = tall > 0 ? tall / 2f : (top + bottom) / 2f;
            body.set(10f * unit, middle - room / 2f, wide - 10f * unit, middle + room / 2f);
            float inside = 5f * unit, left = body.left + inside, right = body.right - inside;
            int centre = tabs.length / 2;
            if (tabs.length % 2 == 1 && tabs[centre].kind == CREATE) {
                // The button in the middle stays in the middle. A name that
                // opens takes its room from the tabs on its own side only.
                float half = Math.min(32f * unit, (right - left) / tabs.length / 2f);
                tabs[centre].left = body.centerX() - half;
                tabs[centre].right = body.centerX() + half;
                share(0, centre, left, tabs[centre].left);
                share(centre + 1, tabs.length, tabs[centre].right, right);
            } else {
                share(0, tabs.length, left, right);
            }
        }

        /** The tabs from one to another, side by side between two places on the bar. */
        private void share(int from, int to, float left, float right) {
            int count = to - from;
            if (openBuf.length < count) {
                openBuf = new float[count];
                extraBuf = new float[count];
                edgeBuf = new float[count + 1];
            }
            for (int i = from; i < to; i++) {
                openBuf[i - from] = tabs[i].open;
                extraBuf[i - from] = tabs[i].name == null || tabs[i].kind == CREATE ? 0f
                        : tabs[i].nameWide + 8f * unit + badge(tabs[i]);
            }
            float[] edges = NavPlan.edges(right - left, openBuf, extraBuf, 36f * unit, edgeBuf);
            edgeBuf = edges;
            for (int i = from; i < to; i++) {
                tabs[i].left = left + edges[i - from];
                tabs[i].right = left + edges[i - from + 1];
            }
        }

        /** Each of TikTok's tabs goes under the place its icon is drawn, so that is where it is touched. */
        private void place() {
            for (int i = 0; i < tabs.length; i++) {
                Tab tab = tabs[i];
                View view = tab.view;
                if (view.getWidth() <= 0) continue;
                // the margins of the bar belong to the tabs at its ends
                float left = i == 0 ? 0f : tab.left, right = i == tabs.length - 1 ? wide : tab.right;
                float shift = (left + right) / 2f - (view.getLeft() + view.getWidth() / 2f);
                // a bar that is out of sight has its tabs off the side of the screen, where no finger is
                if (awayTo >= 1f) shift += wide * 3f;
                float stretch = (right - left) / view.getWidth();
                if (Math.abs(view.getPivotX() - view.getWidth() / 2f) > 0.5f) view.setPivotX(view.getWidth() / 2f);
                if (Math.abs(view.getTranslationX() - shift) > 0.5f) view.setTranslationX(shift);
                if (Math.abs(view.getScaleX() - stretch) > 0.002f) view.setScaleX(stretch);
                // still there and still touched, and not drawn
                if (view.getClipBounds() == null) view.setClipBounds(NOTHING);
            }
        }

        @Override
        public void draw(Canvas canvas) {
            if (tabs.length == 0 || body.isEmpty() || away >= 1f) return;
            int veil = away > 0f ? canvas.saveLayerAlpha(body.left - unit, body.top - 8f * unit,
                    body.right + unit, body.bottom + unit, Math.round(255f * (1f - away))) : -1;
            int ink = Md3.ink(ground);
            int shell = mix(ground, ink, 0.055f);
            int edge = mix(shell, ink, 0.14f);
            int pill = mix(shell, accent | 0xFF000000, 0.24f);
            int lit = mix(accent | 0xFF000000, ink, 0.34f);
            int quiet = mix(shell, ink, 0.78f);

            // New rail: a raised tonal surface, with a thin inner highlight instead of TikTok's strip.
            float round = Math.min(body.height() * 0.48f, 28f * unit);
            box.set(body.left, body.top + 1.5f * unit, body.right, body.bottom + 1.5f * unit);
            fill.setColor(0x52000000);
            fill.setAlpha(bright(ground) < 0.45f ? 95 : 42);
            canvas.drawRoundRect(box, round, round, fill);
            box.set(body);
            fill.setColor(shell); fill.setAlpha(246);
            canvas.drawRoundRect(box, round, round, fill);
            fill.setAlpha(255);
            line.setStyle(Paint.Style.STROKE);
            line.setStrokeWidth(Math.max(0.8f, unit));
            line.setColor(edge);
            box.inset(unit * 0.55f, unit * 0.55f);
            canvas.drawRoundRect(box, Math.max(1f, round - unit), Math.max(1f, round - unit), line);
            line.setStyle(Paint.Style.FILL);

            float middle = body.centerY(), icon = 25f * unit, gap = 7f * unit;
            for (Tab tab : tabs) {
                if (tab.shown <= 0.01f) continue;
                int saved = -1;
                if (tab.shown < 0.99f) {
                    saved = canvas.saveLayerAlpha(tab.left, body.top, tab.right, body.bottom,
                            Math.round(tab.shown * 255f));
                }
                float centre = (tab.left + tab.right) / 2f;
                if (tab.kind == CREATE) {
                    create(canvas, centre, middle, ink, lit, tab.press.value);
                } else {
                    float progress = Math.max(0f, Math.min(1f, tab.open));
                    float pop = (float) Math.sin(Math.PI * progress);
                    if (progress > 0.005f) {
                        float half = Math.max(0f, (tab.right - tab.left) / 2f - 2f * unit);
                        half *= 0.84f + 0.16f * progress + 0.025f * pop;
                        box.set(centre - half, body.top + 6f * unit,
                                centre + half, body.bottom - 6f * unit);
                        fill.setColor(pill); fill.setAlpha(Math.round(245f * progress));
                        canvas.drawRoundRect(box, box.height() / 2f, box.height() / 2f, fill);
                        fill.setAlpha(255);
                        // A little Expressive burst grows behind the glyph as the label blooms open.
                        int flourish = expressiveKind(tab.kind);
                        canvas.save();
                        canvas.translate(centre, middle);
                        float radius = icon * (0.39f + 0.13f * progress + 0.07f * pop);
                        float shapeScale = 0.95f + 0.10f * pop;
                        canvas.scale(shapeScale, shapeScale);
                        Expressive.shape(expressive, flourish, 0f, 0f, radius,
                                0.66f + 0.22f * pop, -8f + 16f * progress);
                        fill.setColor(mix(pill, accent | 0xFF000000, 0.30f));
                        fill.setAlpha(Math.round((78f + 95f * progress) * Math.min(1f, progress * 1.8f)));
                        canvas.drawPath(expressive, fill);
                        fill.setAlpha(255);
                        canvas.restore();

                    }

                    float badge = badge(tab);
                    float room = Math.max(0f, tab.right - tab.left - 2f * 8f * unit - icon - gap - badge);
                    float shrink = tab.name == null || tab.nameWide <= room ? 1f
                            : Math.max(0.78f, room / tab.nameWide);
                    float text = tab.name == null ? 0f : Math.min(tab.nameWide * shrink, room);
                    float content = icon + progress * (gap + text + badge);
                    float start = centre - content / 2f;
                    int colour = mix(quiet, lit, progress);
                    int iconSave = canvas.save();
                    canvas.translate(start + icon / 2f, middle);
                    float iconScale = NavPlan.iconScale(progress) + 0.035f * pop;
                    canvas.scale(iconScale, iconScale);
                    emblem(canvas, tab, -icon / 2f, -icon / 2f, icon, colour);
                    canvas.restoreToCount(iconSave);

                    if (tab.name != null && progress > 0.045f && text > 0f) {
                        int clip = canvas.save();
                        canvas.clipRect(start + icon, body.top, Math.min(start + icon + gap + text, tab.right), body.bottom);
                        canvas.translate(NavPlan.labelOffset(progress, unit) - pop * 1.5f * unit, 0f);
                        words.setTextSize(13f * unit * shrink);
                        words.setColor(colour);
                        words.setAlpha(Math.round(255f * Math.min(1f, progress * 1.15f)));
                        Paint.FontMetrics metrics = this.metrics;
                        words.getFontMetrics(metrics);
                        canvas.drawText(tab.name, start + icon + gap,
                                middle - (metrics.ascent + metrics.descent) / 2f, words);
                        words.setAlpha(255);
                        words.setTextSize(13f * unit);
                        canvas.restoreToCount(clip);
                    }
                    if (tab.count != null) {
                        float high = 16f * unit;
                        float shutLeft = start + icon - 9f * unit;
                        float shutUp = Math.max(body.top + unit, middle - icon / 2f - 5f * unit);
                        float openLeft = start + icon + gap + text + 4f * unit;
                        float openUp = middle - high / 2f;
                        float nx = shutLeft + (openLeft - shutLeft) * progress;
                        float ny = shutUp + (openUp - shutUp) * progress;
                        float badgeScale = 1f + 0.22f * Math.max(0f, Math.min(1f, tab.bump.value));
                        canvas.save();
                        canvas.scale(badgeScale, badgeScale, nx + high / 2f, ny + high / 2f);
                        number(canvas, tab.count, nx, ny, mix(shell, pill, progress));
                        canvas.restore();
                    } else if (tab.dot) {
                        spot(canvas, start + icon - 2f * unit, middle - icon / 2f + 3f * unit, shell);
                    }
                }
                if (saved >= 0) canvas.restoreToCount(saved);
            }
            if (veil >= 0) canvas.restoreToCount(veil);
        }

        private int expressiveKind(int kind) {
            switch (kind) {
                case HOME: return Expressive.SUNNY;
                case FRIENDS: return Expressive.CLOVER4;
                case INBOX: return Expressive.BURST12;
                case PROFILE: return Expressive.FLOWER6;
                default: return Expressive.COOKIE7;
            }
        }

        /** The icon of a tab: one of the mod's, or TikTok's own for a tab the mod has none for. */
        private void emblem(Canvas canvas, Tab tab, float left, float top, float size, int colour) {
            Path path = outline(tab.kind, tab.open > 0.5f);
            int saved = canvas.save();
            if (tab.kind == PROFILE && faceShader != null) {
                // the person whose profile it is, in the shape their avatars are in
                float half = size * 0.56f;
                Path shape = AvatarShape.chosenUnit();
                canvas.translate(left + size / 2f, top + size / 2f);
                if (tab.open > 0.01f) {
                    canvas.save();
                    canvas.scale(half + 2f * unit * tab.open, half + 2f * unit * tab.open);
                    fill.setColor(colour);
                    canvas.drawPath(shape, fill);
                    canvas.restore();
                }
                canvas.scale(half, half);
                float side = Math.min(face.getWidth(), face.getHeight());
                faceFit.setTranslate(-face.getWidth() / 2f, -face.getHeight() / 2f);
                faceFit.postScale(2f / side, 2f / side);
                faceShader.setLocalMatrix(faceFit);
                facePaint.setShader(faceShader);
                canvas.drawPath(shape, facePaint);
            } else if (path != null) {
                canvas.translate(left, top);
                canvas.scale(size / 960f, size / 960f);
                canvas.translate(0f, 960f);
                fill.setColor(colour);
                canvas.drawPath(path, fill);
            } else if (tab.view.getChildCount() > 0) {
                View own = tab.view.getChildAt(0);
                if (own.getWidth() > 0 && own.getHeight() > 0) {
                    float scale = size * 1.25f / own.getHeight();
                    canvas.translate(left + size / 2f - own.getWidth() * scale / 2f,
                            top + size / 2f - own.getHeight() * scale / 2f);
                    canvas.scale(scale, scale);
                    try {
                        own.draw(canvas);
                    } catch (Throwable ignored) {
                        // a view that will not draw anywhere but its own place leaves a gap, not a crash
                    }
                }
            }
            canvas.restoreToCount(saved);
        }

        /** The create action: a small expressive flower containing a clear plus. */
        private void create(Canvas canvas, float centre, float middle, int ink, int lit, float press) {
            float half = 17.5f * unit;
            canvas.save();
            canvas.translate(centre, middle);
            drawCreateFace(canvas, expressive, fill, line, createShape(), lit, half, press);
            canvas.restore();
        }

        /** The room a tab's number takes beside its name: nothing for a tab with no number. */
        private float badge(Tab tab) {
            return tab.count == null ? 0f : Math.max(16f * unit, small.measureText(tab.count) + 8f * unit) + 4f * unit;
        }

        private void number(Canvas canvas, String count, float left, float up, int around) {
            float high = 16f * unit, across = Math.max(high, small.measureText(count) + 8f * unit);
            box.set(left - 1.5f * unit, up - 1.5f * unit, left + across + 1.5f * unit, up + high + 1.5f * unit);
            fill.setColor(around);
            canvas.drawRoundRect(box, box.height() / 2f, box.height() / 2f, fill);
            box.set(left, up, left + across, up + high);
            fill.setColor(accent | 0xFF000000);
            canvas.drawRoundRect(box, high / 2f, high / 2f, fill);
            small.setColor(bright(accent) < 0.6f ? 0xFFFFFFFF : 0xFF161823);
            Paint.FontMetrics metrics = small.getFontMetrics();
            canvas.drawText(count, box.centerX(), box.centerY() - (metrics.ascent + metrics.descent) / 2f, small);
        }

        private void spot(Canvas canvas, float x, float y, int around) {
            fill.setColor(around);
            canvas.drawCircle(x, y, 5.5f * unit, fill);
            fill.setColor(accent | 0xFF000000);
            canvas.drawCircle(x, y, 4f * unit, fill);
        }

        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(ColorFilter filter) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    static float bright(int colour) {
        return (0.299f * Color.red(colour) + 0.587f * Color.green(colour) + 0.114f * Color.blue(colour)) / 255f;
    }

    static int mix(int from, int to, float how) {
        if (how <= 0f) return from;
        if (how >= 1f) return to;
        return Color.argb(255,
                Math.round(Color.red(from) + (Color.red(to) - Color.red(from)) * how),
                Math.round(Color.green(from) + (Color.green(to) - Color.green(from)) * how),
                Math.round(Color.blue(from) + (Color.blue(to) - Color.blue(from)) * how));
    }
}
