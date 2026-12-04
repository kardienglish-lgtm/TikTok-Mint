package cat.kardinebi;

import android.content.Context;

import java.util.Random;

/**
 * Which shape each icon tile wears in the icon picker.
 *
 * Until an icon is changed, every tile is a rounded square. Each change picks
 * a new seed, and from that seed each tile gets one of the Material 3 shapes
 * in Expressive, at random.
 */
final class IconGrid {

    static final String KEY_SEED = "icon_shape_seed";

    private IconGrid() {}

    static int seed(Context context) {
        try {
            return AccountAppearance.prefs(context).getInt(KEY_SEED, 0);
        } catch (Throwable ignored) {
            return 0;
        }
    }

    /** A new seed after a change, so the shapes come out different. */
    static void reseed(Context context) {
        try {
            int next = new Random().nextInt(1 << 20) + 1;
            AccountAppearance.prefs(context).edit().putInt(KEY_SEED, next).apply();
        } catch (Throwable ignored) {
        }
    }

    /** Shape kind for tile `index`: -1 is the rounded square, otherwise an Expressive kind. */
    static int kind(int seed, int index) {
        if (seed == 0) return -1;
        return new Random(seed * 31L + index).nextInt(Expressive.KINDS);
    }
}
