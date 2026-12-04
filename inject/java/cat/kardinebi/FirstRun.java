package cat.kardinebi;

import android.app.Activity;
import android.app.Application;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

/**
 * One welcome window on the first start: the bug report and the Telegram channel.
 * It is shown once, after the splash has gone, and never again after it is dismissed.
 */
final class FirstRun implements Application.ActivityLifecycleCallbacks {

    static final String KEY = "welcome_bugs_v1";
    static final String CHANNEL = "https://t.me/TikTokmintt";

    private boolean asked;

    static void install(Application application) {
        application.registerActivityLifecycleCallbacks(new FirstRun());
    }

    @Override public void onActivityResumed(final Activity activity) {
        if (asked) return;
        if (!activity.getClass().getName().contains("MainActivity")) return;
        SharedPreferences prefs = activity.getSharedPreferences(Kardinebi.PREFS, Activity.MODE_PRIVATE);
        if (prefs.getBoolean(KEY, false)) return;
        asked = true;
        // Wait for the splash to leave, so the window does not sit on top of it.
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            try {
                if (activity.isFinishing()) return;
                prefs.edit().putBoolean(KEY, true).apply();
                Panel.with(activity, Skin.material3(activity), "Помогайте нам с багами!")
                        .text("Если вы заметили баг, скопируйте логи и сфоткайте сам баг, "
                                + "и отправьте в наш чат. Так мы быстрее его исправим.")
                        .primary("Перейти в Telegram", () -> {
                            try {
                                activity.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(CHANNEL)));
                            } catch (Throwable ignored) { }
                        })
                        .quiet("Понятно", null)
                        .show();
            } catch (Throwable ignored) { }
        }, 2500);
    }

    @Override public void onActivityCreated(Activity activity, Bundle savedInstanceState) {}
    @Override public void onActivityStarted(Activity activity) {}
    @Override public void onActivityPaused(Activity activity) {}
    @Override public void onActivityStopped(Activity activity) {}
    @Override public void onActivitySaveInstanceState(Activity activity, Bundle outState) {}
    @Override public void onActivityDestroyed(Activity activity) {}
}
