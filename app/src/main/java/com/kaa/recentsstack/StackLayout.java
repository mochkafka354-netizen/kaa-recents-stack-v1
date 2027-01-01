package com.kaa.recentsstack;

import android.view.View;
import android.view.ViewGroup;

public class StackLayout {

    static final int   VISIBLE_CARDS = 4;
    static final float OFFSET_DP     = 18f;
    static final float SCALE_STEP    = 0.05f;

    public static void apply(ViewGroup rv) {
        int count = rv.getChildCount();
        if (count == 0) return;
        float offsetPx = OFFSET_DP * rv.getResources().getDisplayMetrics().density;

        for (int i = 0; i < count; i++) {
            View card = rv.getChildAt(i);
            int depth = (count - 1) - i; // kartu terbaru = depth 0
            if (depth >= VISIBLE_CARDS) {
                card.setVisibility(View.INVISIBLE);
                continue;
            }
            card.setVisibility(View.VISIBLE);
            float scale = 1f - depth * SCALE_STEP;
            card.setPivotX(card.getWidth() / 2f);
            card.setPivotY(card.getHeight() / 2f);
            card.setScaleX(scale);
            card.setScaleY(scale);
            card.setTranslationX(0f);
            card.setTranslationY(-depth * offsetPx);
            card.setAlpha(1f - depth * 0.15f);
            card.setZ(count - depth);
        }
    }
}
