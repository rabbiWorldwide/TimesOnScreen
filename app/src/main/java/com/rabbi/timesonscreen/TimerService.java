package com.rabbi.timesonscreen;

import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.TextView;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Locale;

public class TimerService extends AccessibilityService
        implements SharedPreferences.OnSharedPreferenceChangeListener {

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = this::update;

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            update();
        }
    };

    private SharedPreferences prefs;
    private WindowManager windowManager;
    private WindowManager.LayoutParams params;
    private TextView view;
    private long total;
    private long last;
    private String day;
    private boolean counting;

    @Override
    protected void onServiceConnected() {
        if (view != null) return;

        prefs = getSharedPreferences("timer", MODE_PRIVATE);
        total = prefs.getLong("total", 0);
        day = prefs.getString("day", LocalDate.now().toString());
        last = SystemClock.elapsedRealtime();

        view = new TextView(this);
        view.setTextColor(Color.WHITE);
        view.setBackgroundColor(0x99000000);
        view.setTextSize(12);
        view.setPadding(dp(4), 0, dp(4), 0);
        view.setGravity(Gravity.CENTER);

        int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
        int height = id > 0 ? getResources().getDimensionPixelSize(id) : dp(24);

        params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                height,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.START;
        params.x = prefs.getInt("x", dp(76));
        params.y = prefs.getInt("y", 0);
        if (Build.VERSION.SDK_INT >= 28) {
            params.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        if (Build.VERSION.SDK_INT >= 30) {
            params.setFitInsetsTypes(0);
        }

        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        windowManager.addView(view, params);

        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_SCREEN_ON);
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        filter.addAction(Intent.ACTION_USER_PRESENT);
        registerReceiver(receiver, filter);
        prefs.registerOnSharedPreferenceChangeListener(this);

        update();
    }

    private void update() {
        if (view == null) return;
        handler.removeCallbacks(tick);

        long now = SystemClock.elapsedRealtime();
        long passed = counting ? now - last : 0;
        last = now;

        String today = LocalDate.now().toString();
        if (!today.equals(day)) {
            day = today;
            total = 0;
            passed = Math.min(passed, LocalTime.now().toNanoOfDay() / 1_000_000);
        }
        total += passed;
        prefs.edit().putLong("total", total).putString("day", day).apply();

        long minutes = total / 60000;
        view.setText(String.format(Locale.US, "%dh %02dm", minutes / 60, minutes % 60));
view.setTextColor(minutes >= 150 ? Color.RED : Color.WHITE);
        PowerManager power = (PowerManager) getSystemService(POWER_SERVICE);
        KeyguardManager keyguard = (KeyguardManager) getSystemService(KEYGUARD_SERVICE);
        counting = power.isInteractive() && !keyguard.isKeyguardLocked();
        if (counting) handler.postDelayed(tick, 1000);
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences p, String key) {
        if (view != null && ("x".equals(key) || "y".equals(key))) {
            params.x = p.getInt("x", dp(76));
            params.y = p.getInt("y", 0);
            windowManager.updateViewLayout(view, params);
        }
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        update();
    }

    @Override
    public void onInterrupt() {
    }

    @Override
    public void onDestroy() {
        if (view != null) {
            update();
            handler.removeCallbacks(tick);
            unregisterReceiver(receiver);
            prefs.unregisterOnSharedPreferenceChangeListener(this);
            windowManager.removeView(view);
            view = null;
        }
        super.onDestroy();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
