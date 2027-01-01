package com.kaa.recentsstack;

import android.content.SharedPreferences;
import android.graphics.Outline;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;

public class StackLayout {

    // true: task pertama di recents jadi kartu paling depan. Ganti ke false kalau urutannya terbalik.
    static final boolean FRONT_IS_FIRST = true;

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
        float viewW = rv.getWidth();
        float viewH = rv.getHeight();
        int scrollX = rv.getScrollX();

        for (int depth = 0; depth < count; depth++) {
            int idx = FRONT_IS_FIRST ? depth : (count - 1 - depth);
            View card = rv.getChildAt(idx);

            if (depth >= p.cards) {
                card.setVisibility(View.INVISIBLE);
                continue;
            }
            card.setVisibility(View.VISIBLE);

            float cw = card.getWidth();
            float ch = card.getHeight();
            if (cw <= 0 || ch <= 0) continue;

            float n = depth / (float) span;
            float t = (float) Math.pow(n, p.curve);
            float k = t * span;
            float s = Math.max(0.3f, 1f - k * p.stepFrac);
            float tx = -k * p.peekFrac * cw;

            // posisi tujuan pusat kartu di layar
            float targetCx = viewW / 2f + tx;
            float targetCy = viewH / 2f;
            // posisi pusat kartu saat ini di layar (tanpa translasi)
            float curCx = card.getLeft() + cw / 2f - scrollX;
            float curCy = card.getTop() + ch / 2f;

            card.setPivotX(cw / 2f);
            card.setPivotY(ch / 2f);
            card.setScaleX(s);
            card.setScaleY(s);
            card.setTranslationX(targetCx - curCx);
            card.setTranslationY(targetCy - curCy);
            card.setAlpha(1f);
            card.setZ(count - depth);
            roundCorners(card, radiusPx);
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
