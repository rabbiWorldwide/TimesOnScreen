package com.rabbi.timesonscreen;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Button;
import android.widget.LinearLayout;

public class MainActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 200, 48, 48);

        add(layout, "Turn on timer (Accessibility)", () ->
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        add(layout, "Move left", () -> move("x", -8));
        add(layout, "Move right", () -> move("x", 8));
        add(layout, "Move up", () -> move("y", -4));
        add(layout, "Move down", () -> move("y", 4));

        setContentView(layout);
    }

    private void add(LinearLayout layout, String text, Runnable action) {
        Button button = new Button(this);
        button.setText(text);
        button.setOnClickListener(v -> action.run());
        layout.addView(button);
    }

    private void move(String key, int step) {
        SharedPreferences prefs = getSharedPreferences("timer", MODE_PRIVATE);
        float density = getResources().getDisplayMetrics().density;
        int start = key.equals("x") ? Math.round(76 * density) : 0;
        int value = prefs.getInt(key, start) + Math.round(step * density);
        prefs.edit().putInt(key, value).apply();
    }
}
