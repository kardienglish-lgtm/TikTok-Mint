package cat.kardinebi;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.widget.TextView;

import java.io.File;

/**
 * One typeface, everywhere TikTok writes.
 *
 * There is no single place an app's font is decided, so this works from two
 * ends. Anywhere TikTok sets a typeface itself the call is rewritten to come
 * through here and is answered with the chosen one. And every piece of text on
 * its way into a view already passes the mod -- that is how a badge becomes a
 * picture -- so the font is set there too, which reaches the great many views
 * that never ask for a typeface at all and simply inherit one.
 *
 * The choices are the ones the phone already has, plus any `.ttf` or `.otf`
 * file you point at: it is copied into the mod's own folder, because a file
 * picked out of Downloads is a borrowed handle that will not be readable on
 * the next start.
 */
public final class Fonts {

    private Fonts() {}

    public static final String KEY = "font";
    public static final String KEY_EMOJI = "font_emoji";
    public static final String KEY_BOLD = "font_bold";

    /**
     * The emoji packs on offer, each fetched the first time it is chosen.
     *
     * All of them are open: Twemoji is CC-BY, Noto is under the Open Font
     * Licence, Blobmoji is Noto's older round faces kept going by somebody
     * else under the same licence. Apple's is not here and will not be -- it
     * is theirs and not redistributable -- but any font file will do, so
     * nothing stops you pointing at one you own.
     */
    public static final String TWEMOJI = "twemoji";
    public static final String NOTO = "noto";
    public static final String BLOBMOJI = "blobmoji";
    public static final String EMOJI_FILE = "emoji_file";

    /**
     * Every pack rides inside the apk. Nothing is fetched, ever.
     *
     * They came to twenty-four megabytes between them, on an apk that is three
     * hundred and sixty -- which is a better trade than a setting that says it
     * is downloading something and gives no sign of when it will be done.
     */

    private static String packAsset(Context context, String which) {
        return EmojiPackManager.asset(context, which);
    }

    /** The names of the ones that need no file. */
    public static final String SYSTEM = "";
    public static final String SANS = "sans-serif";
    public static final String SANS_LIGHT = "sans-serif-light";
    public static final String SANS_CONDENSED = "sans-serif-condensed";
    public static final String SERIF = "serif";
    public static final String MONOSPACE = "monospace";
    public static final String CURSIVE = "cursive";
    public static final String FILE = "file";

    public static final String[] EMOJI_PACKS = {SYSTEM, TWEMOJI, NOTO, BLOBMOJI};

    /** TikTok's own text face. Read from the host app's assets at run time; never copied into the mod. */
    public static final String TIKTOK = "tiktok";
    public static final String TIKTOK_ASSET = "font/TikTok-Text-Regular.otf";

    /** The choices offered on the font page: the phone's own, Roboto, and TikTok when the app carries it. */
    public static final String[] PRESETS = {
            SYSTEM, SANS, TIKTOK,
    };

    /** Whether the host app actually ships the TikTok face; the picker hides the choice when it does not. */
    public static boolean tiktokPresent(Context context) {
        if (context == null) return false;
        try {
            context.getAssets().open(TIKTOK_ASSET).close();
            return true;
        } catch (Throwable missing) {
            return false;
        }
    }

    private static volatile String chosen;
    private static volatile String chosenEmoji;
    private static volatile Typeface face;
    private static volatile boolean looked;

    // ---------------------------------------------------------- the choice

    public static String name() {
        String known = chosen;
        if (known != null) return known;
        SharedPreferences prefs = prefs();
        // before the app has a context there is nothing to read, and writing
        // "the phone's own" down as the answer meant the chosen font never
        // arrived for the rest of the run
        if (prefs == null) return SYSTEM;
        String value = prefs.getString(KEY, SANS);
        chosen = value;
        return value;
    }

    /** Weight of the interface text, 0 (unchanged) to 100 (heaviest). */
    public static final String KEY_WEIGHT = "font_weight";

    public static int weight() {
        SharedPreferences p = prefs();
        return p == null ? 0 : p.getInt(KEY_WEIGHT, 0);
    }

    public static void setWeight(int value) {
        SharedPreferences p = prefs();
        int clamped = Math.max(0, Math.min(100, value));
        if (p != null) p.edit().putInt(KEY_WEIGHT, clamped).apply();
        forget();
        new android.os.Handler(android.os.Looper.getMainLooper()).post(Themes::repaintVisible);
    }

    public static boolean isBold() {
        SharedPreferences p = prefs();
        return p != null && (p.getBoolean(KEY_BOLD, false) || p.getInt(KEY_WEIGHT, 0) >= 50);
    }

    public static void setBold(boolean bold) {
        SharedPreferences p = prefs();
        if (p != null) p.edit().putBoolean(KEY_BOLD, bold).apply();
        forget();
        new android.os.Handler(android.os.Looper.getMainLooper()).post(Themes::repaintVisible);
    }

    public static void choose(String value) {
        // the phone's own font is the empty name, so an empty pick is a real choice
        // (it used to return here and never be saved, which left the old font on)
        if (value == null || value.trim().isEmpty()) value = SYSTEM;
        chosen = value;
        forget();
        SharedPreferences prefs = prefs();
        if (prefs != null) prefs.edit().putString(KEY, value).apply();
        new android.os.Handler(android.os.Looper.getMainLooper()).post(Themes::repaintVisible);
    }

    public static String emoji() {
        String known = chosenEmoji;
        if (known != null) return known;
        SharedPreferences prefs = prefs();
        if (prefs == null) return SYSTEM;
        String value = prefs.getString(KEY_EMOJI, SYSTEM);
        chosenEmoji = value;
        return value;
    }

    public static void chooseEmoji(Context context, String value) {
        if (value == null) value = SYSTEM;
        if (context == null) context = Kardinebi.context();
        if (EmojiPackManager.find(context, value) == null) value = SYSTEM;
        chosenEmoji = value;
        forget();
        SharedPreferences prefs = prefs();
        if (prefs != null) prefs.edit().putString(KEY_EMOJI, value).apply();
    }

    private static void forget() {
        face = null;
        looked = false;
        styleBase=null;styled=new Typeface[4];
    }

    static void reload() {
        chosen = null;
        chosenEmoji = null;
        forget();
    }

    /** Every pack is in the apk, so one is ready the moment it is chosen. */
    public static boolean emojiReady(Context context) {
        return EmojiPackManager.ready(context, emoji());
    }

    /**
     * Twemoji as a typeface, straight out of the apk.
     *
     * Used for the flags beside the countries whatever else is chosen: a flag
     * is the one emoji where the phone's own is often a pair of letters in a
     * box, and this one is always a flag.
     */
    public static Typeface twemoji(Context context) {
        Typeface known = bundled;
        if (known != null) return known;
        try {
            String asset = packAsset(context, TWEMOJI);
            if (asset == null) return null;
            known = Typeface.createFromAsset(context.getAssets(), asset);
            bundled = known;
            return known;
        } catch (Throwable error) {
            Diary.note("twemoji: " + error);
            return null;
        }
    }

    private static volatile Typeface bundled;

    /** Where a font picked out of the phone's storage is kept. */
    public static File file(Context context) {
        return AccountAppearance.file(context,"font");
    }

    /**
     * Take a font the person picked.
     *
     * Copied rather than remembered: the uri a picker hands over is readable
     * now and not after a restart, and a font that vanishes overnight would be
     * a mystery rather than a setting.
     */
    public static boolean take(Context context, android.net.Uri uri) {
        return take(context, uri, false);
    }

    public static boolean take(Context context, android.net.Uri uri, boolean forEmoji) {
        Hooks.hit("font.take");
        final SharedPreferences destination=AccountAppearance.prefs(context);
        final String owner=AccountAppearance.scope(context);
        File temporary = null;
        try {
            File out = forEmoji ? emojiFile(context, EMOJI_FILE) : file(context);
            File parent = out.getParentFile();
            if (parent != null) parent.mkdirs();
            temporary = new File(parent, out.getName() + ".tmp");
            java.io.InputStream in = context.getContentResolver().openInputStream(uri);
            if (in == null) return false;
            java.io.FileOutputStream sink = new java.io.FileOutputStream(temporary);
            try {
                byte[] buffer = new byte[16384];
                int read;
                long total = 0;
                while ((read = in.read(buffer)) > 0) {
                    total += read;
                    if (total > 24L * 1024 * 1024) return false;
                    sink.write(buffer, 0, read);
                }
            } finally {
                sink.close();
                in.close();
            }

            // refuse it here rather than have every screen fall back silently
            Typeface test = Typeface.createFromFile(temporary);
            if (test == null) return false;
            if (!temporary.renameTo(out)) return false;
            destination.edit().putString(forEmoji?KEY_EMOJI:KEY,forEmoji?EMOJI_FILE:FILE).apply();
            if(owner.equals(AccountAppearance.scope(context)))reload();
            return true;
        } catch (Throwable error) {
            Hooks.fail("font.take", error);
            return false;
        } finally {
            if (temporary != null && temporary.isFile()) temporary.delete();
        }
    }

    static File emojiFile(Context context, String which) {
        if(EMOJI_FILE.equals(which))return AccountAppearance.file(context,"emoji-custom");
        return new File(context.getFilesDir(), "kardinebi/emoji-" + which);
    }

    // ----------------------------------------------------------- using it

    /** The chosen typeface, or null to leave whatever was there alone. */
    public static Typeface chosenFace() {
        // asked for every label the app writes, so the answer once known is
        // read without waiting for anybody
        if (looked) return face;
        return lookedUp();
    }

    private static synchronized Typeface lookedUp() {
        if (looked) return face;
        // built under the lock and only then called built: the flag used to
        // go up first, so whatever asked next was handed nothing
        face = build();
        // the phone's own font is null on purpose (nothing to change), but a
        // weight or bold still has to reach its text: start from the system face
        if (face == null && weightWanted()) face = Typeface.DEFAULT;
        looked = true;
        return face;
    }

    /** Whether a weight or bold is asked for, which needs a face to work from. */
    private static boolean weightWanted() {
        return weight() > 0 || isBold();
    }

    /**
     * The letters and the emoji, as one typeface.
     *
     * Android will not let an app replace only the emoji, because a typeface
     * covers whatever it covers and an emoji font has no letters in it. What
     * it will do, from Android 10, is take a family and a list of families to
     * fall back to -- so the answer is one typeface built out of two: the
     * letters from the chosen font, and anything the letters do not cover from
     * the emoji font. Which is exactly what the phone's own font does, with
     * its own emoji font at the end.
     *
     * Below Android 10 there is no such thing, so the letters are changed and
     * the emoji stay the phone's own.
     */
    private static Typeface build() {
        Context context = Kardinebi.context();
        return build(context, name(), emoji());
    }

    /** A non-persistent settings preview of a selected pack. */
    public static Typeface preview(Context context, String emojiPack) {
        return build(context, name(), emojiPack);
    }

    private static Typeface build(Context context, String letters, String emoji) {

        Typeface plain = null;
        sourceFamily = letters;
        sourceFile = null;
        sourceTiktok = false;
        try {
            if (FILE.equals(letters)) {
                File font = context == null ? null : file(context);
                if (font != null && font.isFile()) plain = Typeface.createFromFile(font);
                sourceFile = font;
            } else if (TIKTOK.equals(letters)) {
                sourceTiktok = true;
                try {
                    plain = context == null ? null
                            : Typeface.createFromAsset(context.getAssets(), TIKTOK_ASSET);
                } catch (Throwable missing) {
                    plain = null;
                }
                if (plain == null) {
                    // said plainly in the log, then Roboto: never a silent wrong face
                    Diary.note("font: TikTok face not in this app, using Roboto");
                    plain = Typeface.create(SANS, Typeface.NORMAL);
                }
            } else if (!SYSTEM.equals(letters)) {
                // by file first. A phone that does not register "monospace"
                // or "cursive" hands back plain Roboto for them without
                // saying so, and the choice looks broken rather than missing
                File font = systemFont(letters);
                sourceFile = font;
                if (font != null) plain = Typeface.createFromFile(font);
                if (plain == null) plain = Typeface.create(letters, Typeface.NORMAL);
            }
        } catch (Throwable error) {
            Diary.note("font: " + error);
        }

        if (context == null || SYSTEM.equals(emoji)
                || android.os.Build.VERSION.SDK_INT < 29) {
            if (context == null) looked = false;
            return plain;
        }

        String asset = packAsset(context, emoji);
        if (asset != null) return hybrid(context, letters, null, asset);

        File pack = emojiFile(context, emoji);
        if (!pack.isFile()) return plain;
        return hybrid(context, letters, pack, null);
    }

    /**
     * The letters and the emoji as one typeface.
     *
     * `pack` is a file on disk, or null for the one inside the apk -- which is
     * read through the asset manager rather than as a file, because an asset
     * is not one.
     */
    private static Typeface hybrid(Context context, String letters, File pack,
                                   String asset) {
        try {
            File base = FILE.equals(letters) ? file(context) : systemFont(letters);
            if (base == null || !base.isFile()) return null;

            android.graphics.fonts.FontFamily letterFamily =
                    new android.graphics.fonts.FontFamily.Builder(
                            new android.graphics.fonts.Font.Builder(base).build()).build();

            android.graphics.fonts.Font.Builder emojiFont = asset != null
                    ? new android.graphics.fonts.Font.Builder(context.getAssets(), asset)
                    : new android.graphics.fonts.Font.Builder(pack);
            android.graphics.fonts.FontFamily emojiFamily =
                    new android.graphics.fonts.FontFamily.Builder(emojiFont.build()).build();

            return new Typeface.CustomFallbackBuilder(letterFamily)
                    .addCustomFallback(emojiFamily)
                    .build();
        } catch (Throwable error) {
            Diary.note("emoji: " + error);
            return null;
        }
    }

    /**
     * The file behind one of the phone's own font families.
     *
     * Needed twice over. Building letters and emoji into one typeface wants a
     * file, not a family name. And a phone that never registered "monospace"
     * or "cursive" answers Typeface.create with plain Roboto and says nothing.
     */
    private static File systemFont(String family) {
        for (String path : filesFor(family)) {
            File file = new File(path);
            if (file.isFile()) return file;
        }
        for (String path : filesFor(SANS)) {
            File file = new File(path);
            if (file.isFile()) return file;
        }
        return null;
    }

    private static String[] filesFor(String family) {
        if (MONOSPACE.equals(family)) {
            return new String[]{
                    "/system/fonts/DroidSansMono.ttf",
                    "/system/fonts/RobotoMono-Regular.ttf",
                    "/system/fonts/CutiveMono.ttf",
            };
        }
        if (SERIF.equals(family)) {
            return new String[]{
                    "/system/fonts/NotoSerif-Regular.ttf",
                    "/system/fonts/Tinos-Regular.ttf",
                    "/system/fonts/DroidSerif-Regular.ttf",
            };
        }
        if (CURSIVE.equals(family)) {
            return new String[]{
                    "/system/fonts/DancingScript-Regular.ttf",
                    "/system/fonts/NotoSerif-Italic.ttf",
                    "/system/fonts/Roboto-Italic.ttf",
            };
        }
        if (SANS_LIGHT.equals(family)) {
            return new String[]{
                    "/system/fonts/Roboto-Light.ttf",
                    "/system/fonts/NotoSans-Light.ttf",
            };
        }
        if (SANS_CONDENSED.equals(family)) {
            return new String[]{
                    "/system/fonts/RobotoCondensed-Regular.ttf",
                    "/system/fonts/NotoSansCondensed-Regular.ttf",
            };
        }
        return new String[]{
                "/system/fonts/Roboto-Regular.ttf",
                "/system/fonts/NotoSans-Regular.ttf",
                "/system/fonts/DroidSans.ttf",
        };
    }

    /**
     * Set the font on a view that is about to show text.
     *
     * Keeps the weight the view already had: a bold name stays bold, because
     * what is being changed is the shape of the letters and not the emphasis.
     */
    private static final class OwnedFont {
        Typeface original,applied;OwnedFont(Typeface original){this.original=original;}
    }
    private static final java.util.Map<TextView,OwnedFont> ownedFonts=
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<TextView,OwnedFont>());
    private static Typeface styleBase;
    private static Typeface[] styled=new Typeface[4];
    public static void applyTree(android.view.View root) {
        // no font chosen and none to give back: nothing on the screen to visit
        if(chosenFace()==null && ownedFonts.isEmpty())return;
        long probe=Probe.start();applyTree(root,0,new int[]{4000});Probe.stop(Probe.FONTS,probe);
    }

    /** Whether this kind of view draws pictures with its letters, and must keep its own font. */
    private static final java.util.concurrent.ConcurrentHashMap<Class<?>,Boolean> glyphs=
            new java.util.concurrent.ConcurrentHashMap<Class<?>,Boolean>();
    private static boolean drawsGlyphs(android.view.View view){
        Class<?> type=view.getClass();Boolean known=glyphs.get(type);
        if(known==null){
            // worked out once for each class: this used to make a lowercase
            // copy of the class name for every label the app wrote
            String kind=type.getName().toLowerCase(java.util.Locale.ROOT);
            known=Boolean.valueOf(kind.contains("icon") || kind.contains("emoji"));glyphs.put(type,known);
        }
        return known.booleanValue();
    }
    private static void applyTree(android.view.View root,int depth,int[] budget) {
        if(root==null || depth>40 || --budget[0]<0)return;
        if(root instanceof TextView)apply((TextView)root);
        if(root instanceof android.view.ViewGroup){
            android.view.ViewGroup group=(android.view.ViewGroup)root;
            for(int i=0;i<group.getChildCount() && budget[0]>0;i++)applyTree(group.getChildAt(i),depth+1,budget);
        }
    }
    public static void apply(TextView view) {
        if(view==null)return;
        Typeface wanted=chosenFace();
        if(wanted==null && ownedFonts.isEmpty())return;
        if(drawsGlyphs(view))return;
        try{
            Typeface had=view.getTypeface();OwnedFont mine=ownedFonts.get(view);
            if(wanted==null){
                if(mine!=null){if(had==mine.applied)view.setTypeface(mine.original);ownedFonts.remove(view);}return;
            }
            if(mine==null){mine=new OwnedFont(had);ownedFonts.put(view,mine);}
            else if(had!=mine.applied)mine.original=had;
            Typeface out=keep(wanted,mine.original);
            if(out!=had)view.setTypeface(out);mine.applied=out;
        }catch(Throwable ignored){}
    }

    public static void setText(TextView view,int resource){view.setText(resource);apply(view);}
    public static void setHint(TextView view,int resource){view.setHint(resource);apply(view);}
    public static void setHint(TextView view,CharSequence text){view.setHint(text);apply(view);}
    public static void setTextAppearance(TextView view,int resource){view.setTextAppearance(resource);apply(view);}
    public static void setTextAppearance(TextView view,Context context,int resource){view.setTextAppearance(context,resource);apply(view);}

    // --------------------------------------------- where TikTok sets one

    public static void setTypeface(TextView view, Typeface face) {
        try {
            Typeface wanted=chosenFace();
            if(wanted==null && ownedFonts.isEmpty()){view.setTypeface(face);return;}
            boolean replace=wanted!=null && !drawsGlyphs(view);
            view.setTypeface(replace?keep(wanted,face):face);
            if(replace){OwnedFont mine=new OwnedFont(face);mine.applied=view.getTypeface();ownedFonts.put(view,mine);}
            else ownedFonts.remove(view);
        } catch (Throwable error) {
            // The call being replaced must still happen: a font is a luxury,
            // the app setting its own typeface is not.
            try { view.setTypeface(face); } catch (Throwable ignored) {}
        }
    }
    public static void setTypeface(TextView view, Typeface face, int style) {
        try {
            Typeface wanted=chosenFace();
            if(wanted==null && ownedFonts.isEmpty()){view.setTypeface(face,style);return;}
            boolean replace=wanted!=null && !drawsGlyphs(view);
            view.setTypeface(replace?wanted:face,style);
            if(replace){OwnedFont mine=new OwnedFont(Typeface.create(face,style));mine.applied=view.getTypeface();ownedFonts.put(view,mine);}
            else ownedFonts.remove(view);
        } catch (Throwable error) {
            try { view.setTypeface(face, style); } catch (Throwable ignored) {}
        }
    }

    public static Typeface setTypeface(android.graphics.Paint paint, Typeface face) {
        try {
            Typeface wanted = chosenFace();
            return paint.setTypeface(wanted == null ? face : keep(wanted, face));
        } catch (Throwable error) {
            try { return paint.setTypeface(face); } catch (Throwable ignored) { return face; }
        }
    }

    /** Which file the chosen face was read from, so a heavier weight can be read from a real one. */
    private static String sourceFamily = SANS;
    private static File sourceFile;
    private static boolean sourceTiktok;
    private static Typeface weightBase;
    private static final java.util.HashMap<Integer, Typeface> weighted =
            new java.util.HashMap<Integer, Typeface>();

    /**
     * Ours, at the weight theirs was going to be.
     *
     * A typeface made from one file has one weight, so asking it for another
     * changes nothing. The heavier faces are therefore read from their own
     * files: TikTok's Medium and Bold, the phone's Roboto Medium and Bold, or
     * the picked file with the weight set on it. Where no heavier file exists
     * the strokes are thickened instead, so the setting is always visible.
     */
    private static Typeface keep(Typeface wanted, Typeface theirs) {
        try {
            int style = theirs == null ? Typeface.NORMAL : theirs.getStyle();
            int w = weight();
            boolean italic = (style & Typeface.ITALIC) != 0;
            int css;
            if (w > 0) css = 400 + w * 5;
            else if (isBold() || (style & Typeface.BOLD) != 0) css = 700;
            else css = 400;
            if (css == 400 && !italic) return wanted;

            synchronized (Fonts.class) {
                if (weightBase != wanted) { weightBase = wanted; weighted.clear(); }
                int key = css * 2 + (italic ? 1 : 0);
                Typeface known = weighted.get(key);
                if (known != null) return known;
                Typeface built = buildWeighted(wanted, css, italic);
                if (built == null) {
                    // no file of its own at that weight: thicken the one we have
                    int synthetic = (css >= 600 ? Typeface.BOLD : Typeface.NORMAL)
                            | (italic ? Typeface.ITALIC : 0);
                    built = Typeface.create(wanted, synthetic);
                    if (css >= 600 && built == wanted) {
                        Diary.warn("font weight: no heavier file for this face, keeping regular strokes");
                    }
                }
                weighted.put(key, built);
                return built;
            }
        } catch (Throwable ignored) {
            return wanted;
        }
    }

    /** The face at a given weight, read from a file that has that weight, or null. */
    private static Typeface buildWeighted(Typeface wanted, int css, boolean italic) {
        if (android.os.Build.VERSION.SDK_INT < 26) return null;
        try {
            Typeface.Builder builder = null;
            if (sourceTiktok) {
                Context context = Kardinebi.context();
                if (context == null) return null;
                String asset = css < 500 ? TIKTOK_ASSET
                        : css < 650 ? "font/TikTok-Text-Medium.otf"
                        : "font/TikTok-Text-Bold.otf";
                builder = new Typeface.Builder(context.getAssets(), asset);
            } else {
                File heavier = systemWeightFile(sourceFamily, css);
                // no file of its own at this weight: a regular file set to a
                // heavier weight draws the same strokes, so let keep() thicken it
                if (heavier == null && css >= 600) return null;
                File source = heavier != null ? heavier : sourceFile;
                if (source == null || !source.isFile()) return null;
                builder = new Typeface.Builder(source);
            }
            return builder.setWeight(css).setItalic(italic).build();
        } catch (Throwable error) {
            Diary.note("font weight: " + error);
            return null;
        }
    }

    /** The phone's own heavier Roboto or Noto file for a family, when it has one. */
    private static File systemWeightFile(String family, int css) {
        if (!SANS.equals(family)) return null;
        String[] names = css >= 600
                ? new String[]{"Roboto-Bold.ttf", "NotoSans-Bold.ttf"}
                : css >= 500
                ? new String[]{"Roboto-Medium.ttf", "NotoSans-Medium.ttf"}
                : new String[]{};
        for (String name : names) {
            File file = new File("/system/fonts/" + name);
            if (file.isFile()) return file;
        }
        return null;
    }

    private static SharedPreferences prefs() {
        Context context = Kardinebi.context();
        if (context == null) return null;
        return AccountAppearance.prefs(context);
    }
}
