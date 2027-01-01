package com.kaa.recentsstack;

import android.content.SharedPreferences;
import android.view.View;
import android.view.ViewGroup;

public class StackLayout {

    public static class Params {
        public int cards;
        public float offsetDp;
        public float scaleStep;
        public float curve;
        public float widthFactor;

        public static Params from(SharedPreferences sp) {
            Params p = new Params();
            p.cards = sp.getInt(Config.K_CARDS, Config.DEF_CARDS);
            p.offsetDp = sp.getInt(Config.K_OFFSET, Config.DEF_OFFSET);
            p.scaleStep = sp.getInt(Config.K_SCALE, Config.DEF_SCALE) / 100f;
            p.curve = sp.getInt(Config.K_CURVE, Config.DEF_CURVE) / 10f;
            p.widthFactor = sp.getInt(Config.K_WIDTH, Config.DEF_WIDTH) / 100f;
            return p;
        }
    }

    public static void apply(ViewGroup rv, Params p) {
        int count = rv.getChildCount();
        if (count == 0) return;

        float density = rv.getResources().getDisplayMetrics().density;
        int span = Math.max(1, p.cards - 1);

        for (int i = 0; i < count; i++) {
            View card = rv.getChildAt(i);
            int depth = (count - 1) - i; // kartu terbaru = depth 0

            if (depth >= p.cards) {
                card.setVisibility(View.INVISIBLE);
                continue;
            }
            card.setVisibility(View.VISIBLE);

            float n = depth / (float) span;                  // 0..1
            float t = (float) Math.pow(n, p.curve);          // bentuk lengkung

            float scale = Math.max(0.3f, 1f - t * p.scaleStep * span);
            float translateY = -t * p.offsetDp * density * span;
            float alpha = Math.max(0.2f, 1f - t * 0.15f * span);

            card.setPivotX(card.getWidth() / 2f);
            card.setPivotY(card.getHeight() / 2f);
            card.setScaleX(scale * p.widthFactor);
            card.setScaleY(scale);
            card.setTranslationX(0f);
            card.setTranslationY(translateY);
            card.setAlpha(alpha);
            card.setZ(count - depth);
        }
    }
}
