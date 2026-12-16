package com.gathin.tvhome;

import android.content.Context;
import android.provider.Settings;

/**
 * The TV's screen-off timeout (Settings.System.SCREEN_OFF_TIMEOUT): how long without input the set waits before
 * the display turns off and the screensaver (ClockDream, because screensaver_activate_on_sleep is on) appears.
 * Shown and changed from Launcher settings; needs WRITE_SECURE_SETTINGS granted over ADB (or the TV's own UI).
 */
final class IdleTimeout {
    /** Offered minutes; a tap moves to the next larger value, wrapping back to the first. */
    static final int[] CHOICES = {1, 2, 5, 10, 15, 30};
    /** Android TV's usual default when the setting cannot be read. */
    static final int DEFAULT_MINUTES = 5;

    private IdleTimeout() {}

    /**
     * Timeout in whole minutes, or -1 when the TV has "Never" (SCREEN_OFF_TIMEOUT at its maximum value, which
     * Android TV uses for the "Never turn off" option).
     */
    static int minutes(int milliseconds) {
        if (milliseconds >= Integer.MAX_VALUE - 1000) return -1;
        return Math.round(milliseconds / 60000f);
    }

    /** Next offered choice after the current value; wraps to the first after the last. */
    static int next(int currentMinutes) {
        for (int choice : CHOICES) {
            if (choice > currentMinutes) return choice;
        }
        return CHOICES[0];
    }

    static int currentMinutes(Context c) {
        try {
            int ms = Settings.System.getInt(c.getContentResolver(),
                    Settings.System.SCREEN_OFF_TIMEOUT, DEFAULT_MINUTES * 60000);
            return minutes(ms);
        } catch (Exception e) {
            return DEFAULT_MINUTES;
        }
    }

    /** Writes the system screen-off timeout; false when the permission is missing or the write is refused. */
    static boolean setMinutes(Context c, int minutes) {
        try {
            return Settings.System.putInt(c.getContentResolver(),
                    Settings.System.SCREEN_OFF_TIMEOUT, minutes * 60000);
        } catch (Exception e) {
            return false;
        }
    }
}
