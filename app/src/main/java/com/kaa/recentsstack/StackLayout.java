package com.kaa.recentsstack;

import android.content.SharedPreferences;
import android.graphics.Outline;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;

public class StackLayout {

    // jarak antar kartu di layar, relatif terhadap lebar kartu
    static final float GAP = 0.08f;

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

            // posisi pusat kartu saat ini di layar, dari layout asli launcher
            float natCx = card.getLeft() + cw / 2f - scrollX;
            float spacing = cw * (1f + GAP);
            // k < 0: kartu di kiri fokus, k >= 0: kartu fokus dan kanan
            float k = (natCx - viewCx) / spacing;

            card.setPivotX(cw / 2f);
            card.setPivotY(ch / 2f);
            roundCorners(card, radiusPx);

            if (k >= 0f) {
                // fokus dan kanan: posisi asli, hanya dibulatkan
                card.setVisibility(View.VISIBLE);
                card.setScaleX(1f);
                card.setScaleY(1f);
                card.setTranslationX(0f);
                card.setTranslationY(0f);
                card.setAlpha(1f);
                card.setZ(p.cards + 1);
                continue;
            }

            float depth = -k;
            if (depth >= p.cards) {
                card.setVisibility(View.INVISIBLE);
                continue;
            }
            card.setVisibility(View.VISIBLE);

            // posisi tumpukan untuk lapisan ini
            float dc = Math.min(depth, p.cards - 1);
            float n = dc / span;
            float t = (float) Math.pow(n, p.curve);
            float layers = t * span;
            float stackScale = Math.max(0.3f, 1f - layers * p.stepFrac);
            float stackCx = viewCx - layers * p.peekFrac * cw;

            // blend dari posisi asli ke tumpukan, supaya saat digeser tidak loncat
            float w = Math.min(1f, depth);
            float scale = 1f + (stackScale - 1f) * w;
            float finalCx = natCx + (stackCx - natCx) * w;

            card.setScaleX(scale);
            card.setScaleY(scale);
            card.setTranslationX(finalCx - natCx);
            card.setTranslationY(0f);
            card.setAlpha(1f);
            card.setZ(p.cards - dc + 1);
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
