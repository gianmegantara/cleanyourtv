package com.gathin.tvhome;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.accessibilityservice.AccessibilityService;

/**
 * On-TV choice for the screensaver: after it has been showing for N minutes, put the TV into standby, separately
 * from the TV's own sleep timer. Stored in the launcher's "launcher_settings" preferences; 0 is Off.
 */
final class ScreensaverSleep {
    static final String KEY = "screensaver_sleep_minutes";
    /** Off, then the offered delays in minutes. */
    static final int[] CHOICES = {0, 5, 10, 15, 30};

    private ScreensaverSleep() {}

    /** The chosen delay in minutes; anything not in CHOICES (or unset) is Off (0). */
    static int minutes(Context c) {
        int value = c.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE).getInt(KEY, 0);
        for (int choice : CHOICES) {
            if (choice == value) return value;
        }
        return 0;
    }

    /** Delay in milliseconds before standby; 0 when off. */
    static long delayMs(Context c) {
        return minutes(c) * 60_000L;
    }

    /** Next value when the settings row is tapped: Off -> 5 -> 10 -> 15 -> 30 -> Off. */
    static int next(int current) {
        for (int i = 0; i < CHOICES.length; i++) {
            if (CHOICES[i] == current) return CHOICES[(i + 1) % CHOICES.length];
        }
        return CHOICES[0];
    }

    /**
     * Puts the TV in standby through the running accessibility helper, the same GLOBAL_ACTION_LOCK_SCREEN the
     * "sleep" action word uses (Android 9+). Does nothing when no helper is bound; the screensaver then simply
     * stays on screen as before.
     */
    static void lockScreen() {
        if (Build.VERSION.SDK_INT < 28) return;
        AccessibilityService service = HomeKeyService.running != null ? HomeKeyService.running
                : InputKeyService.running;
        if (service != null) service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN);
    }
}
