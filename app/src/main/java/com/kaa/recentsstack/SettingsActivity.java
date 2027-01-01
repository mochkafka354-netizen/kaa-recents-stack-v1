package com.kaa.recentsstack;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

public class SettingsActivity extends Activity {

    private SharedPreferences sp;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        sp = getSharedPreferences(Config.PREFS, MODE_PRIVATE);

        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(20);
        root.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(this);
        title.setText("Recent Stack");
        title.setTextSize(22);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(0, 0, 0, dp(8));
        root.addView(title);

        Switch sw = new Switch(this);
        sw.setText("Aktifkan tumpukan");
        sw.setChecked(sp.getBoolean(Config.K_ENABLED, Config.DEF_ENABLED));
        sw.setOnCheckedChangeListener((b, checked) ->
                sp.edit().putBoolean(Config.K_ENABLED, checked).apply());
        sw.setPadding(0, dp(8), 0, dp(8));
        root.addView(sw);

        addSlider(root, Config.K_CARDS, "Jumlah kartu", 2, 8, Config.DEF_CARDS);
        addSlider(root, Config.K_RADIUS, "Radius sudut kartu (dp)", 0, 60, Config.DEF_RADIUS);
        addSlider(root, Config.K_PEEK, "Lebar intipan kartu belakang (%)", 0, 50, Config.DEF_PEEK);
        addSlider(root, Config.K_STEP, "Pengecilan per lapis (%)", 0, 15, Config.DEF_STEP);
        addSlider(root, Config.K_CURVE, "Kelengkungan", 5, 30, Config.DEF_CURVE);

        TextView hint = new TextView(this);
        hint.setText("Kelengkungan: di bawah 1.0 = membulat, 1.0 = lurus, di atas 1.0 = runcing.\n"
                + "Setelah mengubah pengaturan, paksa henti launcher atau restart HP.");
        hint.setPadding(0, dp(12), 0, dp(16));
        root.addView(hint);

        Button reset = new Button(this);
        reset.setText("Kembalikan default");
        reset.setOnClickListener(v -> {
            sp.edit().clear().apply();
            recreate();
        });
        root.addView(reset);

        scroll.addView(root);
        setContentView(scroll);
    }

    private void addSlider(LinearLayout root, String key, String label, int min, int max, int def) {
        TextView tv = new TextView(this);
        tv.setPadding(0, dp(12), 0, dp(4));
        SeekBar sb = new SeekBar(this);
        sb.setMax(max - min);

        int cur = sp.getInt(key, def);
        sb.setProgress(cur - min);
        tv.setText(label + ": " + format(key, cur));

        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
                int v = progress + min;
                tv.setText(label + ": " + format(key, v));
                if (fromUser) sp.edit().putInt(key, v).apply();
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });

        root.addView(tv);
        root.addView(sb);
    }

    private String format(String key, int v) {
        if (Config.K_CURVE.equals(key)) return String.format("%.1f", v / 10f);
        if (Config.K_PEEK.equals(key) || Config.K_STEP.equals(key)) return v + " %";
        if (Config.K_RADIUS.equals(key)) return v + " dp";
        return String.valueOf(v);
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }
}
