package com.kaa.recentsstack;

import android.content.SharedPreferences;
import android.graphics.Outline;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;

public class StackLayout {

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

        for (int i = 0; i < count; i++) {
            View card = rv.getChildAt(i);
            int depth = (count - 1) - i; // kartu terbaru = depth 0

            if (depth >= p.cards) {
                card.setVisibility(View.INVISIBLE);
                continue;
            }
            card.setVisibility(View.VISIBLE);

            float n = depth / (float) span;
            float t = (float) Math.pow(n, p.curve);
            float k = t * span; // total lapisan relatif untuk kartu ini

            float w = card.getWidth();
            float scale = Math.max(0.3f, 1f - k * p.stepFrac);

            card.setPivotX(w / 2f);
            card.setPivotY(card.getHeight() / 2f);
            card.setScaleX(scale);
            card.setScaleY(scale);
            card.setTranslationY(0f);
            card.setTranslationX(-k * p.peekFrac * w); // intipan di sisi kiri
            card.setAlpha(1f);
            card.setZ(count - depth);
            roundCorners(card, radiusPx);
        }
    }

    public static void reset(ViewGroup rv) {
        for (int i = 0; i < rv.getChildCount(); i++) {
            View c = rv.getChildAt(i);
            c.setScaleX(1f);
            c.setScaleY(1f);
            c.setTranslationX(0f);
            c.setTranslationY(0f);
            c.setAlpha(1f);
            c.setClipToOutline(false);
        }
    }

    private static void roundCorners(View v, float radiusPx) {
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
