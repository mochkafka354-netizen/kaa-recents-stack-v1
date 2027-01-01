package com.kaa.recentsstack;

import android.content.SharedPreferences;
import android.graphics.Outline;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;

import java.util.Map;
import java.util.WeakHashMap;

public class StackLayout {

    static final float GAP = 0.08f;

    // kartu yang sedang ditumpuk atau disembunyikan oleh modul.
    // kartu lain tidak disentuh, supaya animasi launcher tidak terganggu.
    private static final Map<View, Boolean> STACKED = new WeakHashMap<>();
    private static final Map<View, Boolean> HIDDEN = new WeakHashMap<>();
    // nilai transform terakhir yang kita tulis, untuk deteksi animasi launcher
    private static final Map<View, float[]> LAST = new WeakHashMap<>();
    private static int lastCount = -1;

    public static class Params {
        public boolean enabled;
        public int cards;
        public float radiusDp;
        public float peekFrac;
        public float stepFrac;
        public float curve;

        public static Params from(SharedPreferences sp) {
            Params p = new Params();
            p.enabled = sp.getBoolean(Config.K_ENABLED, Config.DEF_ENABLED);
            p.cards = sp.getInt(Config.K_CARDS, Config.DEF_CARDS);
            p.radiusDp = sp.getInt(Config.K_RADIUS, Config.DEF_RADIUS);
            p.peekFrac = sp.getInt(Config.K_PEEK, Config.DEF_PEEK) / 100f;
            p.stepFrac = sp.getInt(Config.K_STEP, Config.DEF_STEP) / 100f;
            p.curve = sp.getInt(Config.K_CURVE, Config.DEF_CURVE) / 10f;
            return p;
        }
    }

    public static void apply(ViewGroup rv, Params p) {
        int count = rv.getChildCount();
        if (count == 0) return;

        float density = rv.getResources().getDisplayMetrics().density;
        float radiusPx = p.radiusDp * density;
        int span = Math.max(1, p.cards - 1);
        float viewCx = rv.getWidth() / 2f;
        int scrollX = rv.getScrollX();

        if (count != lastCount) {
            resetStacked(rv);
            lastCount = count;
        }

        for (int i = 0; i < count; i++) {
            View card = rv.getChildAt(i);
            if (isBackground(card)) continue;
            float cw = card.getWidth();
            float ch = card.getHeight();
            if (cw <= 0 || ch <= 0) continue;

            float natCx = card.getLeft() + cw / 2f - scrollX;
            float spacing = cw * (1f + GAP);
            float k = (natCx - viewCx) / spacing;

            if (STACKED.containsKey(card) && takenOver(card)) {
                // launcher sedang menganimasikan kartu ini (misalnya dihapus): lepaskan
                STACKED.remove(card);
                LAST.remove(card);
                card.setScaleX(1f);
                card.setScaleY(1f);
                continue;
            }

            if (k >= 0f) {
                // kartu fokus dan kanan: jangan sentuh kecuali dulu pernah ditumpuk
                if (HIDDEN.remove(card) != null) card.setVisibility(View.VISIBLE);
                if (STACKED.remove(card) != null) {
                    LAST.remove(card);
                    card.setScaleX(1f);
                    card.setScaleY(1f);
                    card.setTranslationX(0f);
                    card.setTranslationY(0f);
                    card.setAlpha(1f);
                    card.setClipToOutline(false);
                }
                continue;
            }

            float depth = -k;
            if (depth >= p.cards) {
                card.setVisibility(View.INVISIBLE);
                HIDDEN.put(card, Boolean.TRUE);
                continue;
            }
            if (HIDDEN.remove(card) != null) card.setVisibility(View.VISIBLE);

            float dc = Math.min(depth, p.cards - 1);
            float n = dc / span;
            float t = (float) Math.pow(n, p.curve);
            float layers = t * span;
            float stackScale = Math.max(0.3f, 1f - layers * p.stepFrac);
            float stackCx = viewCx - layers * p.peekFrac * cw;

            float w = Math.min(1f, depth);
            float scale = 1f + (stackScale - 1f) * w;
            float finalCx = natCx + (stackCx - natCx) * w;

            card.setPivotX(cw / 2f);
            card.setPivotY(ch / 2f);
            card.setScaleX(scale);
            card.setScaleY(scale);
            card.setTranslationX(finalCx - natCx);
            card.setTranslationY(0f);
            card.setAlpha(1f);
            card.setZ(p.cards - dc + 1);
            roundCorners(card, radiusPx);
            STACKED.put(card, Boolean.TRUE);
            LAST.put(card, new float[]{finalCx - natCx, 0f, scale});
        }
        mirrorBackgrounds(rv, scrollX);
    }

    private static boolean takenOver(View card) {
        float[] l = LAST.get(card);
        if (l == null) return false;
        return Math.abs(card.getTranslationX() - l[0]) > 1f
                || Math.abs(card.getTranslationY() - l[1]) > 1f
                || Math.abs(card.getScaleX() - l[2]) > 0.01f;
    }

    private static void resetStacked(ViewGroup rv) {
        for (int i = 0; i < rv.getChildCount(); i++) {
            View c = rv.getChildAt(i);
            if (!STACKED.containsKey(c)) continue;
            boolean animated = takenOver(c);
            c.setScaleX(1f);
            c.setScaleY(1f);
            if (!animated) {
                c.setTranslationX(0f);
                c.setTranslationY(0f);
            }
            c.setClipToOutline(false);
        }
        STACKED.clear();
        LAST.clear();
    }

    private static boolean isBackground(View v) {
        if (v.getId() == View.NO_ID) return false;
        try {
            String name = v.getResources().getResourceEntryName(v.getId());
            return name != null && name.toLowerCase().contains("taskviewbackground");
        } catch (Exception e) {
            return false;
        }
    }

    // view background kartu ikut mengikuti transform kartu terdekatnya
    private static void mirrorBackgrounds(ViewGroup rv, int scrollX) {
        int n = rv.getChildCount();
        for (int i = 0; i < n; i++) {
            View bg = rv.getChildAt(i);
            if (!isBackground(bg)) continue;

            float bgCx = bg.getLeft() + bg.getWidth() / 2f - scrollX;
            View best = null;
            float bestD = Float.MAX_VALUE;
            for (int j = 0; j < n; j++) {
                View c = rv.getChildAt(j);
                if (c == bg || isBackground(c)) continue;
                float d = Math.abs(c.getLeft() + c.getWidth() / 2f - scrollX - bgCx);
                if (d < bestD) {
                    bestD = d;
                    best = c;
                }
            }
            if (best == null) continue;

            bg.setPivotX(bg.getWidth() / 2f);
            bg.setPivotY(bg.getHeight() / 2f);
            bg.setScaleX(best.getScaleX());
            bg.setScaleY(best.getScaleY());
            bg.setTranslationX(best.getTranslationX());
            bg.setTranslationY(best.getTranslationY());
            bg.setAlpha(best.getAlpha());
            bg.setVisibility(best.getVisibility());
        }
    }

    private static void roundCorners(View v, float radiusPx) {
        v.setElevation(0f);
        v.setClipToOutline(true);
        v.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radiusPx);
            }
        });
        v.invalidateOutline();
    }
}
