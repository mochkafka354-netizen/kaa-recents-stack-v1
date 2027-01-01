package com.kaa.recentsstack;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.provider.Settings;
import android.widget.Toast;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

public class SettingsActivity extends Activity {

    private static final int BG = 0xFF1C1C1E;
    private static final int PREVIEW_BG = 0xFF2A2A2D;

    private SharedPreferences sp;
    private StackPreviewView preview;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        sp = getSharedPreferences(Config.PREFS, MODE_PRIVATE);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(20);
        root.setPadding(pad, pad, pad, pad);

        TextView title = text("Recent Stack", 22);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(0, 0, 0, dp(12));
        root.addView(title);

        // area preview
        FrameLayout previewBox = new FrameLayout(this);
        previewBox.setBackgroundColor(PREVIEW_BG);
        preview = new StackPreviewView(this);
        previewBox.addView(preview, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(260)));
        LinearLayout.LayoutParams boxLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(260));
        boxLp.setMargins(0, 0, 0, dp(16));
        root.addView(previewBox, boxLp);

        Switch sw = new Switch(this);
        sw.setText("Aktifkan tumpukan");
        sw.setTextColor(Color.WHITE);
        sw.setTextSize(16);
        sw.setChecked(sp.getBoolean(Config.K_ENABLED, Config.DEF_ENABLED));
        sw.setOnCheckedChangeListener((b, checked) -> {
            sp.edit().putBoolean(Config.K_ENABLED, checked).apply();
            refreshPreview();
        });
        sw.setPadding(0, dp(8), 0, dp(8));
        root.addView(sw);

        addSlider(root, Config.K_CARDS, "Jumlah kartu", 2, 8, Config.DEF_CARDS);
        addSlider(root, Config.K_RADIUS, "Radius sudut kartu (dp)", 0, 60, Config.DEF_RADIUS);
        addSlider(root, Config.K_PEEK, "Lebar intipan kartu belakang (%)", 0, 50, Config.DEF_PEEK);
        addSlider(root, Config.K_STEP, "Pengecilan per lapis (%)", 0, 15, Config.DEF_STEP);
        addSlider(root, Config.K_CURVE, "Kelengkungan", 5, 30, Config.DEF_CURVE);
        addSlider(root, Config.K_WIDTH, "Lebar kartu (%)", 80, 120, Config.DEF_WIDTH);

        TextView hint = text("Kelengkungan: di bawah 1.0 = membulat, 1.0 = lurus, di atas 1.0 = runcing.\n"
                + "Setelah mengubah pengaturan, paksa henti launcher atau restart HP untuk menerapkannya di recent apps.", 13);
        hint.setTextColor(0xFFAAAAAA);
        hint.setPadding(0, dp(12), 0, dp(16));
        root.addView(hint);

        Button reset = new Button(this);
        reset.setText("Kembalikan default");
        reset.setOnClickListener(v -> {
            sp.edit().clear().apply();
            recreate();
        });
        root.addView(reset);

        Button restart = new Button(this);
        restart.setText("Restart launcher");
        restart.setOnClickListener(v -> restartLauncher());
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.setMargins(0, dp(8), 0, 0);
        root.addView(restart, rlp);

        scroll.addView(root);
        setContentView(scroll);
        refreshPreview();
    }

    private void refreshPreview() {
        if (preview != null) preview.setParams(StackLayout.Params.from(sp));
    }

    private void addSlider(LinearLayout root, String key, String label, int min, int max, int def) {
        TextView tv = text("", 15);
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
                if (fromUser) {
                    sp.edit().putInt(key, v).apply();
                    refreshPreview();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });

        root.addView(tv);
        root.addView(sb);
    }

    private TextView text(String s, int size) {
        TextView tv = new TextView(this);
        tv.setText(s);
        tv.setTextSize(size);
        tv.setTextColor(Color.WHITE);
        return tv;
    }

    private String format(String key, int v) {
        if (Config.K_CURVE.equals(key)) return String.format("%.1f", v / 10f);
        if (Config.K_PEEK.equals(key) || Config.K_STEP.equals(key) || Config.K_WIDTH.equals(key)) return v + " %";
        if (Config.K_RADIUS.equals(key)) return v + " dp";
        return String.valueOf(v);
    }

    private static final String LAUNCHER_PKG = "com.transsion.XOSLauncher";

    private void restartLauncher() {
        new Thread(() -> {
            boolean ok = false;
            try {
                Process pr = Runtime.getRuntime().exec(
                        new String[]{"su", "-c", "am force-stop " + LAUNCHER_PKG});
                ok = pr.waitFor() == 0;
            } catch (Exception ignored) {
            }
            final boolean done = ok;
            runOnUiThread(() -> {
                if (done) {
                    Toast.makeText(this, "Launcher di-restart", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(this, "Tanpa root. Paksa henti launcher dari info app.", Toast.LENGTH_LONG).show();
                    Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:" + LAUNCHER_PKG));
                    startActivity(i);
                }
            });
        }).start();
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }
}
