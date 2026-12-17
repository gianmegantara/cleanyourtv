package com.gathin.tvhome;

import android.app.Activity;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;

/**
 * The clock screensaver shown by Home itself after home_idle_clock_minutes without input. Some TVs' own
 * screens (CVTE's live TV) do not keep the screen on, so the system screensaver would cut into programmes;
 * this one only ever starts from Home. Any key returns to Home.
 */
public class ClockActivity extends Activity {
    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LauncherLocale.wrap(base));   // locale
    }


    private ClockScene scene;
    private WeatherTicker weatherTicker;
    private final android.os.Handler handler = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable sleepRunnable = ScreensaverSleep::lockScreen;

    @Override
    @SuppressWarnings("deprecation")
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.dream_clock);
        weatherTicker = new WeatherTicker(this, () -> WeatherViews.bind(findViewById(R.id.dreamWeather),
                findViewById(R.id.dreamForecast), findViewById(R.id.dreamUpdated), this));
        WeatherViews.bind(findViewById(R.id.dreamWeather), findViewById(R.id.dreamForecast),
                findViewById(R.id.dreamUpdated), this);
        ClockFormat.apply(getWindow().getDecorView(), Config.load(this).clockFormat);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE);
        scene = new ClockScene(getWindow().getDecorView());
        scene.useHomeWallpaper(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        scene.start();
        if (weatherTicker != null) weatherTicker.start();
        // Optional auto screen-off: after the chosen minutes of clock screensaver, put the TV in standby.
        handler.removeCallbacks(sleepRunnable);
        long delay = ScreensaverSleep.delayMs(this);
        if (delay > 0) handler.postDelayed(sleepRunnable, delay);
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(sleepRunnable);
        if (weatherTicker != null) weatherTicker.stop();
        scene.stop();
        super.onPause();
        finish();   // never left behind in the back stack
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        // The key that wakes the clock should not also act on Home, so it is consumed here.
        if (event.getAction() == KeyEvent.ACTION_UP) finish();
        return true;
    }

    @Override
    public boolean dispatchGenericMotionEvent(MotionEvent event) {
        finish();
        return true;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void finish() {
        super.finish();
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    }
}
