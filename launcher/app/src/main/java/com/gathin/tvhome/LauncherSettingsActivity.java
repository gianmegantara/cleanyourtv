package com.gathin.tvhome;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.LinearLayout;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Remote-friendly settings owned by the launcher; system settings stay one row away. */
public final class LauncherSettingsActivity extends Activity {
    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LauncherLocale.wrap(base));   // locale
    }

    static final String EXTRA_REORDER = "com.gathin.tvhome.extra.REORDER_FROM_SETTINGS";
    private SharedPreferences choices;
    private final TextView[] columnChoices = new TextView[4];
    private final TextView[] rowChoices = new TextView[4];
    private static final int[] DOCK_OPACITIES = {100, 70, 50, 30};
    private final TextView[] dockChoices = new TextView[DOCK_OPACITIES.length];
    private static final String[] CLOCK_FORMATS = {"system", "12", "24"};
    private final TextView[] clockChoices = new TextView[CLOCK_FORMATS.length];
    private TextView wallpaperChoice;
    private TextView animationsChoice;
    private TextView advancedChoice;
    private TextView followThemeChoice;
    private TextView openOnStartChoice;
    private TextView languageChoice;
    private TextView weatherChoice;
    private TextView weatherCityChoice;
    private TextView weatherUnitChoice;
    private TextView weatherRefreshChoice;
    private TextView weatherForecastChoice;
    /** On-TV language tags: System/theme, English, Indonesian. */
    private static final String[] LANGUAGES = {"", "en", "in"};
    private TextView statsChoice;
    private TextView screensaverAfterChoice;
    private TextView screensaverSleepChoice;
    private TextView inputsConnectedChoice;
    private TextView releaseTilesChoice;
    private TextView backupChoice;
    private int columns;
    private int rowsBelowDock;
    private int dockOpacity;
    private String clockFormat;
    private boolean animations;
    private boolean advancedEffects;
    private boolean showStats;
    private boolean releaseTilesDefault;
    private boolean inputsConnectedDefault;
    /** A choice changed here: refresh the backup file quietly when the screen closes. */
    private boolean backupDirty;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_launcher_settings);
        choices = getSharedPreferences(Config.SETTINGS_NAME, MODE_PRIVATE);
        Config config = Config.load(this);
        View reorderChoice = findViewById(R.id.reorderChoice);
        reorderChoice.setVisibility(config.launcherSettingsButton ? View.VISIBLE : View.GONE);
        reorderChoice.setOnClickListener(v -> {
            setResult(RESULT_OK, new Intent().putExtra(EXTRA_REORDER, true));
            finish();
        });
        columns = config.columns;
        rowsBelowDock = config.rowsBelowDock;
        dockOpacity = config.dockOpacity;
        clockFormat = config.clockFormat;
        animations = config.animations;
        advancedEffects = config.animations && config.advancedEffects;
        showStats = choices.getBoolean("show_stats", config.showStats);
        releaseTilesDefault = config.releaseTilesWhenHidden;
        inputsConnectedDefault = config.inputsConnectedOnly;

        int[] ids = {R.id.columns4, R.id.columns5, R.id.columns6, R.id.columns7};
        for (int i = 0; i < ids.length; i++) {
            final int value = i + 4;
            columnChoices[i] = findViewById(ids[i]);
            columnChoices[i].setOnClickListener(v -> {
                if (columns == value) return;
                columns = value;
                choices.edit().putInt("columns", value).apply();
                changed();
                refresh();
            });
        }
        int[] rowIds = {R.id.rows0, R.id.rows1, R.id.rows2, R.id.rows3};
        for (int i = 0; i < rowIds.length; i++) {
            final int value = i;
            rowChoices[i] = findViewById(rowIds[i]);
            rowChoices[i].setOnClickListener(v -> {
                if (rowsBelowDock == value) return;
                rowsBelowDock = value;
                choices.edit().putInt(Config.ROWS_BELOW_DOCK_KEY, value).apply();
                changed();
                refresh();
            });
        }
        int[] dockIds = {R.id.dock100, R.id.dock70, R.id.dock50, R.id.dock30};
        for (int i = 0; i < dockIds.length; i++) {
            final int value = DOCK_OPACITIES[i];
            dockChoices[i] = findViewById(dockIds[i]);
            dockChoices[i].setOnClickListener(v -> {
                if (dockOpacity == value) return;
                dockOpacity = value;
                choices.edit().putInt(Config.DOCK_OPACITY_KEY, value).apply();
                changed();
                refresh();
            });
        }
        int[] clockIds = {R.id.clockSystem, R.id.clock12, R.id.clock24};
        for (int i = 0; i < clockIds.length; i++) {
            final String value = CLOCK_FORMATS[i];
            clockChoices[i] = findViewById(clockIds[i]);
            clockChoices[i].setOnClickListener(v -> {
                if (value.equals(clockFormat)) return;
                clockFormat = value;
                choices.edit().putString(Config.CLOCK_FORMAT_KEY, value).apply();
                changed();
                refresh();
            });
        }
        // Mirror text alignment without globally opting the launcher into RTL. Numeric rows
        // still need explicit ordering in Android's no-supportsRtl compatibility mode.
        if (getResources().getBoolean(R.bool.rtl_menu_bar))
            findViewById(android.R.id.content).setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        if (getResources().getBoolean(R.bool.rtl_app_grid)) {
            reverseRow(columnChoices);
            reverseRow(rowChoices);
            reverseRow(dockChoices);
            reverseRow(clockChoices);
        }
        wallpaperChoice = findViewById(R.id.wallpaperChoice);
        wallpaperChoice.setOnClickListener(v -> showWallpaperPicker());
        animationsChoice = findViewById(R.id.animationsChoice);
        animationsChoice.setOnClickListener(v -> {
            animations = !animations;
            if (!animations) advancedEffects = false;
            choices.edit().putBoolean("animations", animations)
                    .putBoolean("advanced_effects", advancedEffects).apply();
            changed();
            refresh();
        });
        advancedChoice = findViewById(R.id.advancedChoice);
        advancedChoice.setOnClickListener(v -> {
            if (advancedEffects) {
                setAdvanced(false);
            } else {
                new AlertDialog.Builder(this)
                        .setTitle(R.string.advanced_effects)
                        .setMessage(R.string.advanced_effects_warning)
                        .setPositiveButton(R.string.enable, (dialog, which) -> setAdvanced(true))
                        .setNegativeButton(android.R.string.cancel, null)
                        .show();
            }
        });
        openOnStartChoice = findViewById(R.id.openOnStartChoice);
        if (config.openOnStartChoice) {
            openOnStartChoice.setVisibility(View.VISIBLE);
            openOnStartChoice.setOnClickListener(v -> showOpenOnStartPicker());
        }
        // Fork: on-TV language override (System / English / Bahasa Indonesia). Stored in this launcher's own
        // preferences so it wins over config.xml/config.json until "Follow theme" clears it.
        languageChoice = findViewById(R.id.languageChoice);
        languageChoice.setOnClickListener(v -> {
            String current = choices.getString("locale", "");
            int index = 0;
            for (int i = 0; i < LANGUAGES.length; i++) {
                if (LANGUAGES[i].equals(current)) {
                    index = (i + 1) % LANGUAGES.length;
                    break;
                }
            }
            choices.edit().putString("locale", LANGUAGES[index]).apply();
            changed();
            recreate();   // re-attach the base context so this screen and Home reload in the new language
        });
        // Fork: weather choices (on/off, fallback city, unit, refresh interval, forecast). They live in the
        // launcher's own preferences, not in a theme's config.json, so Follow theme leaves them alone.
        weatherChoice = findViewById(R.id.weatherChoice);
        weatherChoice.setOnClickListener(v -> {
            boolean enabled = !WeatherPrefs.enabled(this);
            choices.edit().putBoolean(WeatherPrefs.KEY_ENABLED, enabled).apply();
            if (!enabled) WeatherPrefs.clearCache(this);
            changed();
            refresh();
        });
        weatherCityChoice = findViewById(R.id.weatherCityChoice);
        weatherCityChoice.setOnClickListener(v -> showWeatherCityPicker());
        weatherUnitChoice = findViewById(R.id.weatherUnitChoice);
        weatherUnitChoice.setOnClickListener(v -> {
            choices.edit().putString(WeatherPrefs.KEY_UNIT, WeatherPrefs.fahrenheit(this) ? "c" : "f").apply();
            WeatherPrefs.clearCache(this);
            changed();
            refresh();
        });
        weatherRefreshChoice = findViewById(R.id.weatherRefreshChoice);
        weatherRefreshChoice.setOnClickListener(v -> {
            int current = WeatherPrefs.refreshMinutes(this);
            int next = WeatherPrefs.REFRESH_CHOICES[0];
            for (int i = 0; i < WeatherPrefs.REFRESH_CHOICES.length; i++) {
                if (WeatherPrefs.REFRESH_CHOICES[i] == current) {
                    next = WeatherPrefs.REFRESH_CHOICES[(i + 1) % WeatherPrefs.REFRESH_CHOICES.length];
                    break;
                }
            }
            choices.edit().putInt(WeatherPrefs.KEY_REFRESH, next).apply();
            changed();
            refresh();
        });
        weatherForecastChoice = findViewById(R.id.weatherForecastChoice);
        weatherForecastChoice.setOnClickListener(v -> {
            boolean enabled = !WeatherPrefs.forecastEnabled(this);
            choices.edit().putBoolean(WeatherPrefs.KEY_FORECAST, enabled).apply();
            changed();
            refresh();
        });
        statsChoice = findViewById(R.id.statsChoice);
        statsChoice.setOnClickListener(v -> {
            showStats = !showStats;
            choices.edit().putBoolean("show_stats", showStats).apply();
            changed();
            refresh();
        });
        screensaverAfterChoice = findViewById(R.id.screensaverAfterChoice);
        screensaverAfterChoice.setOnClickListener(v -> {
            int next = IdleTimeout.next(IdleTimeout.currentMinutes(this));
            if (IdleTimeout.setMinutes(this, next)) {
                changed();
            } else {
                Toast.makeText(this, R.string.settings_write_denied, Toast.LENGTH_LONG).show();
            }
            refresh();
        });
        screensaverSleepChoice = findViewById(R.id.screensaverSleepChoice);
        screensaverSleepChoice.setOnClickListener(v -> {
            choices.edit().putInt(ScreensaverSleep.KEY,
                    ScreensaverSleep.next(ScreensaverSleep.minutes(this))).apply();
            changed();
            refresh();
        });
        // Fork: the Inputs menu lists only connected inputs (the rest fold behind "More inputs").
        inputsConnectedChoice = findViewById(R.id.inputsConnectedChoice);
        inputsConnectedChoice.setOnClickListener(v -> {
            boolean enabled = !choices.getBoolean("inputs_connected_only", inputsConnectedDefault);
            choices.edit().putBoolean("inputs_connected_only", enabled).apply();
            changed();
            refresh();
        });
        // Fork: release the tile cache while another app is in front (saves RAM, Home rebuilds on return).
        releaseTilesChoice = findViewById(R.id.releaseTilesChoice);
        releaseTilesChoice.setOnClickListener(v -> {
            boolean enabled = !choices.getBoolean("release_tiles", releaseTilesDefault);
            choices.edit().putBoolean("release_tiles", enabled).apply();
            changed();
            refresh();
        });
        // Fork: export/import every on-TV choice as a typed JSON backup in the launcher's files folder.
        backupChoice = findViewById(R.id.backupChoice);
        backupChoice.setOnClickListener(v -> showBackupDialog());
        followThemeChoice = findViewById(R.id.followThemeChoice);
        followThemeChoice.setOnClickListener(v -> {
            if (!hasOnTvChoices()) return;
            choices.edit().remove("columns").remove(Config.ROWS_BELOW_DOCK_KEY).remove("animations")
                    .remove("advanced_effects").remove(Config.WALLPAPER_CHOICE_KEY)
                    .remove(Config.DOCK_OPACITY_KEY).remove(Config.CLOCK_FORMAT_KEY).remove(OpenOnStart.KEY)
                    .remove("show_stats").remove("locale").remove("release_tiles")
                    .remove("inputs_connected_only").commit();
            Config current = Config.load(this);
            columns = current.columns;
            rowsBelowDock = current.rowsBelowDock;
            dockOpacity = current.dockOpacity;
            clockFormat = current.clockFormat;
            animations = current.animations;
            advancedEffects = current.animations && current.advancedEffects;
            showStats = current.showStats;
            changed();
            refresh();
        });
        findViewById(R.id.defaultHomeChoice).setOnClickListener(v ->
                open(new Intent(this, HomeSettingsActivity.class)));
        findViewById(R.id.tvSettingsChoice).setOnClickListener(v ->
                open(SystemSettings.intent(this, Settings.ACTION_SETTINGS)));
        refresh();
        if (config.launcherSettingsButton) reorderChoice.requestFocus();
        else columnChoices[Math.max(0, Math.min(columns - 4, 3))].requestFocus();
    }

    private void reverseRow(TextView[] views) {
        LinearLayout row = (LinearLayout) views[0].getParent();
        row.removeAllViews();
        for (int i = views.length - 1; i >= 0; i--) row.addView(views[i]);
    }

    private void showWallpaperPicker() {
        File dir = Config.dir(this);
        List<File> images = new java.util.ArrayList<>(WallpaperRotation.images(
                dir == null ? null : new File(dir, "wallpapers")));
        // A theme with a single wallpaper.jpg offers that picture too (Config maps the choice back to it).
        File single = dir == null ? null : new File(dir, Config.WALLPAPER_NAME);
        if (single != null && single.isFile()) images.add(0, single);
        String[] labels = new String[images.size() + 1];
        for (int i = 0; i < images.size(); i++) labels[i] = images.get(i).getName();
        labels[images.size()] = getString(R.string.wallpaper_none);
        String current = choices.getString(Config.WALLPAPER_CHOICE_KEY, null);
        int checked = "none".equals(current) ? images.size()
                : indexOf(images, current);
        new AlertDialog.Builder(this)
                .setTitle(R.string.wallpaper_label)
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    dialog.dismiss();
                    if (which == images.size()) {
                        choices.edit().putString(Config.WALLPAPER_CHOICE_KEY, "none").apply();
                    } else {
                        choices.edit().putString(Config.WALLPAPER_CHOICE_KEY,
                                images.get(which).getName()).apply();
                    }
                    changed();
                    Toast.makeText(this, R.string.wallpaper_applied, Toast.LENGTH_SHORT).show();
                    refresh();
                })
                .setNeutralButton(R.string.wallpaper_theme_default, (dialog, which) -> {
                    choices.edit().remove(Config.WALLPAPER_CHOICE_KEY).apply();
                    changed();
                    refresh();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    /** Off, then every app with a TV entry point by name. Saved at once; it is read on the next boot. */
    private void showOpenOnStartPicker() {
        PackageManager pm = getPackageManager();
        List<String[]> apps = new ArrayList<>();
        Intent tv = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
        for (ResolveInfo r : pm.queryIntentActivities(tv, 0)) {
            String pkg = r.activityInfo.packageName;
            if (pkg.equals(getPackageName())) continue;
            boolean seen = false;
            for (String[] a : apps) seen |= a[1].equals(pkg);
            if (!seen) apps.add(new String[]{r.loadLabel(pm).toString(), pkg});
        }
        Collections.sort(apps, (a, b) -> a[0].compareToIgnoreCase(b[0]));
        String[] labels = new String[apps.size() + 1];
        labels[0] = getString(R.string.off);
        String current = choices.getString(OpenOnStart.KEY, "");
        int checked = 0;
        for (int i = 0; i < apps.size(); i++) {
            labels[i + 1] = apps.get(i)[0];
            if (apps.get(i)[1].equals(current)) checked = i + 1;
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.open_on_start_label)
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    dialog.dismiss();
                    if (which == 0) choices.edit().remove(OpenOnStart.KEY).apply();
                    else {
                        OpenOnStart.skipThisBoot(this);
                        choices.edit().putString(OpenOnStart.KEY, apps.get(which - 1)[1]).apply();
                    }
                    refresh();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    /** The picked app's name, its package when it is gone, or Off. */
    private String openOnStartLabel() {
        String pkg = choices.getString(OpenOnStart.KEY, "");
        if (pkg.isEmpty()) return getString(R.string.off);
        try {
            PackageManager pm = getPackageManager();
            return pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
        } catch (PackageManager.NameNotFoundException e) {
            return pkg;
        }
    }

    private static int indexOf(List<File> images, String name) {
        if (name == null) return -1;
        for (int i = 0; i < images.size(); i++) {
            if (images.get(i).getName().equals(name)) return i;
        }
        return -1;
    }

    /**
     * A choice was saved. Home rebuilds when it next resumes because the change count moved, whether these
     * settings are left with Back or with the remote's Home button (which cancels the activity result).
     */
    private void changed() {
        setResult(RESULT_OK);
        backupDirty = true;
        choices.edit().putLong(Config.SETTINGS_REVISION_KEY,
                choices.getLong(Config.SETTINGS_REVISION_KEY, 0) + 1).apply();
    }

    @Override
    protected void onPause() {
        super.onPause();
        // Fork: keep the backup file current after any change made in this screen (quiet, no toast).
        if (backupDirty) {
            backupDirty = false;
            SettingsBackup.export(this);
        }
    }

    private void setAdvanced(boolean enabled) {
        advancedEffects = enabled;
        choices.edit().putBoolean("advanced_effects", enabled).apply();
        changed();
        refresh();
    }

    private void refresh() {
        for (int i = 0; i < columnChoices.length; i++) {
            columnChoices[i].setSelected(columns == i + 4);
        }
        for (int i = 0; i < rowChoices.length; i++) {
            rowChoices[i].setSelected(rowsBelowDock == i);
        }
        for (int i = 0; i < dockChoices.length; i++) {
            dockChoices[i].setSelected(dockOpacity == DOCK_OPACITIES[i]);
        }
        for (int i = 0; i < clockChoices.length; i++) {
            clockChoices[i].setSelected(CLOCK_FORMATS[i].equals(clockFormat));
        }
        animationsChoice.setText(getString(R.string.animations_state,
                getString(animations ? R.string.on : R.string.off)));
        advancedChoice.setText(getString(R.string.advanced_effects_state,
                getString(advancedEffects ? R.string.on : R.string.off)));
        advancedChoice.setEnabled(animations);
        advancedChoice.setAlpha(animations ? 1f : 0.5f);
        String wallpaperCurrent = choices.getString(Config.WALLPAPER_CHOICE_KEY, null);
        wallpaperChoice.setText(getString(R.string.wallpaper_state,
                "none".equals(wallpaperCurrent) ? getString(R.string.wallpaper_none)
                        : wallpaperCurrent != null ? wallpaperCurrent
                        : getString(R.string.wallpaper_theme_default)));
        openOnStartChoice.setText(getString(R.string.open_on_start_state, openOnStartLabel()));
        languageChoice.setText(getString(R.string.language_state, languageLabel()));
        boolean weatherOn = WeatherPrefs.enabled(this);
        weatherChoice.setText(getString(R.string.weather_state, getString(weatherOn ? R.string.on : R.string.off)));
        weatherCityChoice.setText(getString(R.string.weather_city_state, WeatherPrefs.city(this)));
        weatherUnitChoice.setText(getString(R.string.weather_unit_state, WeatherPrefs.fahrenheit(this) ? "°F" : "°C"));
        weatherRefreshChoice.setText(getString(R.string.weather_refresh_state, WeatherPrefs.refreshMinutes(this)));
        boolean forecastOn = WeatherPrefs.forecastEnabled(this);
        weatherForecastChoice.setText(getString(R.string.weather_forecast_state,
                getString(forecastOn ? R.string.on : R.string.off)));
        weatherCityChoice.setAlpha(weatherOn ? 1f : 0.5f);
        weatherUnitChoice.setAlpha(weatherOn ? 1f : 0.5f);
        weatherRefreshChoice.setAlpha(weatherOn ? 1f : 0.5f);
        weatherForecastChoice.setAlpha(weatherOn ? 1f : 0.5f);
        statsChoice.setText(getString(R.string.stats_state, getString(showStats ? R.string.on : R.string.off)));
        int idleMinutes = IdleTimeout.currentMinutes(this);
        screensaverAfterChoice.setText(getString(R.string.screensaver_after_state,
                idleMinutes < 0 ? getString(R.string.never) : getString(R.string.minutes_short, idleMinutes)));
        int sleepMinutes = ScreensaverSleep.minutes(this);
        screensaverSleepChoice.setText(getString(R.string.screensaver_sleep_state,
                sleepMinutes == 0 ? getString(R.string.off) : getString(R.string.minutes_short, sleepMinutes)));
        boolean inputsConnected = choices.getBoolean("inputs_connected_only", inputsConnectedDefault);
        inputsConnectedChoice.setText(getString(R.string.inputs_connected_state,
                getString(inputsConnected ? R.string.on : R.string.off)));
        boolean releaseTiles = choices.getBoolean("release_tiles", releaseTilesDefault);
        releaseTilesChoice.setText(getString(R.string.release_tiles_state,
                getString(releaseTiles ? R.string.on : R.string.off)));
        followThemeChoice.setSelected(!hasOnTvChoices());
    }

    private boolean hasOnTvChoices() {
        return choices.contains("columns") || choices.contains(Config.ROWS_BELOW_DOCK_KEY)
                || choices.contains("animations") || choices.contains("advanced_effects")
                || choices.contains(Config.WALLPAPER_CHOICE_KEY) || choices.contains(Config.DOCK_OPACITY_KEY)
                || choices.contains(Config.CLOCK_FORMAT_KEY) || choices.contains(OpenOnStart.KEY)
                || choices.contains("show_stats") || choices.contains("locale")
                || choices.contains("release_tiles") || choices.contains("inputs_connected_only");
    }

    /** Export or restore the on-TV choices (typed JSON backup next to config.json). */
    private void showBackupDialog() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.backup_title)
                .setItems(new String[]{getString(R.string.backup_export), getString(R.string.backup_import)},
                        (dialog, which) -> {
                            dialog.dismiss();
                            if (which == 0) {
                                File file = SettingsBackup.file(this);
                                boolean ok = SettingsBackup.export(this);
                                Toast.makeText(this, ok && file != null
                                                ? getString(R.string.backup_saved, file.getAbsolutePath())
                                                : getString(R.string.backup_failed),
                                        Toast.LENGTH_LONG).show();
                            } else {
                                File file = SettingsBackup.file(this);
                                if (file == null || !file.isFile()) {
                                    Toast.makeText(this, R.string.backup_missing, Toast.LENGTH_SHORT).show();
                                    return;
                                }
                                int count = SettingsBackup.restore(this);
                                if (count < 0) {
                                    Toast.makeText(this, R.string.backup_failed, Toast.LENGTH_LONG).show();
                                    return;
                                }
                                changed();
                                Toast.makeText(this, getString(R.string.backup_restored, count),
                                        Toast.LENGTH_SHORT).show();
                                recreate();   // the restored language/choices show at once
                            }
                        })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    /** System (or the theme's language), English or Bahasa Indonesia, as saved by the language row. */
    private String languageLabel() {
        String tag = choices.getString("locale", "");
        if ("en".equals(tag)) return getString(R.string.language_english);
        if ("in".equals(tag)) return getString(R.string.language_indonesian);
        return getString(R.string.language_system);
    }

    /** Fallback city typed on the TV; an empty value restores config.xml's weather_city. */
    private void showWeatherCityPicker() {
        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        input.setHint(R.string.weather_city_hint);
        input.setText(WeatherPrefs.city(this));
        int pad = Math.round(16 * getResources().getDisplayMetrics().density);
        input.setPadding(pad, pad, pad, pad);
        new AlertDialog.Builder(this)
                .setTitle(R.string.weather_city_label)
                .setView(input)
                .setPositiveButton(R.string.save, (dialog, which) -> {
                    String value = input.getText().toString().trim();
                    if (value.isEmpty()) choices.edit().remove(WeatherPrefs.KEY_CITY).apply();
                    else choices.edit().putString(WeatherPrefs.KEY_CITY, value).apply();
                    WeatherPrefs.clearCache(this);
                    changed();
                    refresh();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void open(Intent intent) {
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(this, R.string.not_available, Toast.LENGTH_LONG).show();
        }
    }
}
