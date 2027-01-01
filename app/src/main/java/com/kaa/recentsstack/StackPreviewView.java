package com.kaa.recentsstack;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

public class StackPreviewView extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private StackLayout.Params p = new StackLayout.Params();

    public StackPreviewView(Context context) {
        super(context);
    }

    public void setParams(StackLayout.Params params) {
        this.p = params;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float density = getResources().getDisplayMetrics().density;
        float w = getWidth();
        float h = getHeight();

        int cards = p.enabled ? p.cards : 1;
        int span = Math.max(1, cards - 1);
        float cardW = w * 0.55f * p.widthFactor;
        float cardH = h * 0.78f;
        float cx = w * 0.5f;
        float cy = h * 0.5f;
        float radiusPx = p.radiusDp * density;

        // gambar dari belakang ke depan, kartu terbaru di paling atas
        for (int depth = cards - 1; depth >= 0; depth--) {
            float n = depth / (float) span;
            float t = (float) Math.pow(n, p.curve);
            float k = t * span;

            float s = Math.max(0.3f, 1f - k * p.stepFrac);
            float tx = -k * p.peekFrac * cardW;
            float cw = cardW * s;
            float ch = cardH * s;

            float left = cx + tx - cw / 2f;
            float top = cy - ch / 2f;
            RectF r = new RectF(left, top, left + cw, top + ch);

            float rad = Math.min(radiusPx, Math.min(cw, ch) / 2f);
            paint.setColor(cardColor(n));
            canvas.drawRoundRect(r, rad, rad, paint);
        }
    }

    // kartu depan putih, kartu belakang makin abu-abu kebiruan
    private int cardColor(float n) {
        int from = 0xFFFFFFFF;
        int to = 0xFF7F93A1;
        int a = (int) (((from >> 24) & 0xFF) + (((to >> 24) & 0xFF) - ((from >> 24) & 0xFF)) * n);
        int r = (int) (((from >> 16) & 0xFF) + (((to >> 16) & 0xFF) - ((from >> 16) & 0xFF)) * n);
        int g = (int) (((from >> 8) & 0xFF) + (((to >> 8) & 0xFF) - ((from >> 8) & 0xFF)) * n);
        int b = (int) ((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * n);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
