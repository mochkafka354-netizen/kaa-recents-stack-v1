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

        for (int i = 0; i < count; i++) {
            View card = rv.getChildAt(i);
            float cw = card.getWidth();
            float ch = card.getHeight();
            if (cw <= 0 || ch <= 0) continue;

            float natCx = card.getLeft() + cw / 2f - scrollX;
            float spacing = cw * (1f + GAP);
            float k = (natCx - viewCx) / spacing;

            if (k >= 0f) {
                // kartu fokus dan kanan: jangan sentuh kecuali dulu pernah ditumpuk
                if (HIDDEN.remove(card) != null) card.setVisibility(View.VISIBLE);
                if (STACKED.remove(card) != null) {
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
