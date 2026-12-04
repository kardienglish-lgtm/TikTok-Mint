package cat.kardinebi;

import android.content.Context;

/**
 * Called from TikTok's save entry, before it does anything.
 *
 * Two things can happen here. The mod's own formats -- sound only, no sound --
 * take the save over completely: they are made by VideoActions, which fetches
 * the file itself. Every other save is TikTok's own, and it is left to it, with
 * one exception: when "save without the watermark" is on, the address TikTok is
 * about to download is swapped for the clean one first. That swap is the whole
 * of what makes the native save button produce an unstamped file.
 *
 * Returns true only when the mod took the save over.
 */
public final class DownloadGate {

    private DownloadGate() {}

    public static boolean intercept(Context context, Object aweme, String source) {
        try {
            Hooks.hit("download.gate");
            if (context == null || aweme == null) return false;
            int mode = Download.mode();
            if (mode != 2 && mode != 3) {
                // TikTok's own save, from TikTok's own button. Give it the clean
                // address when there is one; if there is not, change nothing.
                int swapped = Download.cleanUp(aweme);
                if (swapped > 0) {
                    Hooks.hit("download.clean");
                    Diary.note("download: clean address on " + swapped + " rendition(s) ("
                            + source + ")");
                }
                return false;
            }
            VideoActions.save(aweme, 0);
            Diary.note("download gate: " + (mode == 2 ? "sound only" : "no sound") + " (" + source + ")");
            return true;
        } catch (Throwable error) {
            Hooks.fail("download.gate", error);
            return false;
        }
    }
}
