package com.kaa.recentsstack;

import android.content.SharedPreferences;
import android.graphics.Outline;
import de.robv.android.xposed.XposedBridge;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.TextView;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

public class StackLayout {

    private static final String TAG = "KaaStack";

    static final float GAP = 0.08f;

    private static final Map<View, Boolean> STACKED = new WeakHashMap<>();
    private static final Map<View, Boolean> HIDDEN = new WeakHashMap<>();
    private static final Map<View, float[]> LAST = new WeakHashMap<>();
    private static int lastCount = -1;

    public static class Params {
        public boolean enabled;
        public int cards;
        public float radiusDp;
        public float peekFrac;
        public float stepFrac;
        public float curve;
        public float widthFactor;

        public static Params from(SharedPreferences sp) {
            Params p = new Params();
            p.enabled = sp.getBoolean(Config.K_ENABLED, Config.DEF_ENABLED);
            p.cards = sp.getInt(Config.K_CARDS, Config.DEF_CARDS);
            p.radiusDp = sp.getInt(Config.K_RADIUS, Config.DEF_RADIUS);
            p.peekFrac = sp.getInt(Config.K_PEEK, Config.DEF_PEEK) / 100f;
            p.stepFrac = sp.getInt(Config.K_STEP, Config.DEF_STEP) / 100f;
            p.curve = sp.getInt(Config.K_CURVE, Config.DEF_CURVE) / 10f;
            p.widthFactor = sp.getInt(Config.K_WIDTH, Config.DEF_WIDTH) / 100f;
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
            dumpChildren(rv);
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
                // launcher sedang menganimasikan kartu ini: lepaskan
                STACKED.remove(card);
                LAST.remove(card);
                card.setScaleX(1f);
                card.setScaleY(1f);
                continue;
            }

            if (k >= 0.5f) {
                // kartu kanan: posisi asli
                setCardBg(card, true);
                if (HIDDEN.remove(card) != null) card.setVisibility(View.VISIBLE);
                if (STACKED.remove(card) != null) {
                    LAST.remove(card);
                    card.setScaleX(1f);
                    card.setScaleY(1f);
                    card.setTranslationX(0f);
                    card.setTranslationY(0f);
                    card.setAlpha(1f);
                    card.setClipToOutline(false);
                    hideLeaves(card, 1f);
                }
                continue;
            }

            card.setPivotX(cw / 2f);
            card.setPivotY(ch / 2f);

            if (k >= 0f) {
                // kartu fokus: ke tengah dan dilebarkan. w = 1 di fokus, 0 di k = 0.5
                if (HIDDEN.remove(card) != null) card.setVisibility(View.VISIBLE);
                float w = 1f - 2f * k;
                float finalCx = natCx + (viewCx - natCx) * w;
                float sx = 1f + (p.widthFactor - 1f) * w;
                card.setScaleX(sx);
                card.setScaleY(1f);
                card.setTranslationX(finalCx - natCx);
                card.setTranslationY(0f);
                card.setAlpha(1f);
                card.setZ(p.cards + 2);
                roundCorners(card, radiusPx);
                hideLeaves(card, 1f);
                setCardBg(card, true);
                STACKED.put(card, Boolean.TRUE);
                LAST.put(card, new float[]{finalCx - natCx, 0f, sx});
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
            float sx = scale * (1f + (p.widthFactor - 1f) * w);

            card.setScaleX(sx);
            card.setScaleY(scale);
            card.setTranslationX(finalCx - natCx);
            card.setTranslationY(0f);
            card.setAlpha(1f);
            card.setZ(p.cards - dc + 1);
            roundCorners(card, radiusPx);
            hideLeaves(card, 0f);
            setCardBg(card, false);
            STACKED.put(card, Boolean.TRUE);
            LAST.put(card, new float[]{finalCx - natCx, 0f, sx});
        }
        mirrorBackgrounds(rv, scrollX);
        applyTitles(rv, scrollX, viewCx);
    }

    // background asli kartu ada DI DALAM kartu (field mBackgroundView / mBackGroundIv di TrTaskView),
    // bukan sibling di RecentsView. Di sini di-show/hide lewat reflection.
    private static final String[] BG_FIELD_NAMES = {"mBackgroundView", "mBackGroundIv"};
    private static final Map<Class<?>, Field[]> BG_FIELD_CACHE = new HashMap<>();

    private static Field[] bgFields(Class<?> cls) {
        Field[] cached = BG_FIELD_CACHE.get(cls);
        if (cached != null) return cached;
        if (Config.DEBUG) XposedBridge.log(TAG + " bgFields cari di " + cls.getName());
        Field[] found = new Field[BG_FIELD_NAMES.length];
        for (int i = 0; i < BG_FIELD_NAMES.length; i++) {
            for (Class<?> c = cls; c != null && found[i] == null; c = c.getSuperclass()) {
                try {
                    Field f = c.getDeclaredField(BG_FIELD_NAMES[i]);
                    f.setAccessible(true);
                    found[i] = f;
                } catch (Throwable ignored) {
                }
            }
        }
        if (Config.DEBUG) {
            for (int i = 0; i < found.length; i++) {
                XposedBridge.log(TAG + " field " + BG_FIELD_NAMES[i] + " = " + (found[i] != null ? "KETEMU" : "tidak ada"));
            }
        }
        BG_FIELD_CACHE.put(cls, found);
        return found;
    }

    private static void setCardBg(View card, boolean show) {
        for (Field f : bgFields(card.getClass())) {
            if (f == null) continue;
            try {
                Object o = f.get(card);
                if (o instanceof View) {
                    View bgv = (View) o;
                    int vis = show ? View.VISIBLE : View.INVISIBLE;
                    if (bgv.getVisibility() != vis) bgv.setVisibility(vis);
                }
            } catch (Throwable ignored) {
            }
        }
    }

    // atur alpha semua view "daun" di dalam kartu (selain ikon dan teks).
    // dipakai untuk mematikan bayangan/dekorasi di kartu belakang.
    private static void hideLeaves(View v, float alpha) {
        if (!(v instanceof ViewGroup)) return;
        ViewGroup g = (ViewGroup) v;
        for (int i = 0; i < g.getChildCount(); i++) {
            View c = g.getChildAt(i);
            if (c instanceof TextView || c instanceof android.widget.ImageView) continue;
            if (c instanceof ViewGroup) {
                hideLeaves(c, alpha);
            } else {
                c.setAlpha(alpha);
            }
        }
    }

    // kartu depan: nama + ikon. kartu belakang: hanya ikon (nama disembunyikan).
    private static void applyTitles(ViewGroup rv, int scrollX, float viewCx) {
        // kartu yang paling dekat ke tengah layar = kartu paling depan
        View focusCard = null;
        float bestFocus = Float.MAX_VALUE;
        int n = rv.getChildCount();
        for (int i = 0; i < n; i++) {
            View c = rv.getChildAt(i);
            if (isBackground(c)) continue;
            float ocx = c.getLeft() + c.getWidth() / 2f + c.getTranslationX() - scrollX;
            float d = Math.abs(ocx - viewCx);
            if (d < bestFocus) {
                bestFocus = d;
                focusCard = c;
            }
        }

        ArrayList<View> titles = new ArrayList<>();
        collectTitles(rv, titles);
        for (View title : titles) {
            // posisi nama dalam koordinat rv (tidak bergantung struktur induknya)
            float tx = 0f;
            View v = title;
            while (v != null && v != rv && v.getParent() instanceof View) {
                tx += v.getX();
                v = (View) v.getParent();
            }
            float tCx = tx + title.getWidth() / 2f;

            // kartu pemilik nama = kartu yang pusatnya paling dekat dengan nama
            View owner = null;
            float bestD = Float.MAX_VALUE;
            for (int i = 0; i < n; i++) {
                View c = rv.getChildAt(i);
                if (isBackground(c)) continue;
                float d = Math.abs((c.getLeft() + c.getWidth() / 2f) - tCx);
                if (d < bestD) {
                    bestD = d;
                    owner = c;
                }
            }

            // hanya nama kartu paling depan yang tampil
            float alpha = (owner != null && owner == focusCard) ? 1f : 0f;
            setTextAlpha(title, alpha);
        }
    }

    private static void collectTitles(View v, ArrayList<View> out) {
        if (v.getClass().getName().contains("IconTitleView")) out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collectTitles(g.getChildAt(i), out);
        }
    }

    private static void setTextAlpha(View v, float alpha) {
        if (v instanceof TextView) {
            v.setAlpha(alpha);
        } else if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) setTextAlpha(g.getChildAt(i), alpha);
        }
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

    // view pendamping kartu: background, shadow, scrim. Semuanya harus ikut transform kartu
    // supaya tidak tertinggal di posisi asli (inilah yang tampil sebagai bayangan hitam).
    private static boolean isBackground(View v) {
        String name = entryName(v);
        if (name == null) return false;
        name = name.toLowerCase();
        return name.contains("taskviewbackground")
                || name.contains("shadow")
                || name.contains("scrim");
    }

    private static String entryName(View v) {
        if (v.getId() == View.NO_ID) return null;
        try {
            return v.getResources().getResourceEntryName(v.getId());
        } catch (Exception e) {
            return null;
        }
    }

    // debug: catat semua child RecentsView saat jumlahnya berubah, supaya nama view bayangan ketahuan
    // debug: catat seluruh tree RecentsView ke log Xposed (LSPosed > Logs), tanpa adb.
    private static void dumpChildren(ViewGroup rv) {
        if (!Config.DEBUG) return;
        XposedBridge.log(TAG + " ---- dump RecentsView, child=" + rv.getChildCount() + " ----");
        dumpTree(rv, 0);
    }

    private static void dumpTree(View v, int depth) {
        if (depth > 4) return;
        StringBuilder ind = new StringBuilder();
        for (int i = 0; i < depth; i++) ind.append("  ");
        XposedBridge.log(TAG + " " + ind + v.getClass().getSimpleName()
                + " id=" + entryName(v)
                + " xy=" + (int) v.getX() + "," + (int) v.getY()
                + " wh=" + v.getWidth() + "x" + v.getHeight()
                + " sc=" + String.format("%.2f", v.getScaleX())
                + " elev=" + v.getElevation()
                + " alpha=" + String.format("%.2f", v.getAlpha())
                + " vis=" + v.getVisibility());
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) dumpTree(g.getChildAt(i), depth + 1);
        }
    }

    // view pendamping (bayangan/background) dicocokkan ke kartu yang area-nya paling
    // banyak tumpang-tindih (rect asli), lalu ditransformasi supaya tepi visualnya
    // sama persis dengan kartu: posisi, skala, dan urutan Z.
    private static void mirrorBackgrounds(ViewGroup rv, int scrollX) {
        int n = rv.getChildCount();
        for (int i = 0; i < n; i++) {
            View bg = rv.getChildAt(i);
            if (!isBackground(bg)) continue;
            int bl = bg.getLeft(), br = bg.getRight(), bt = bg.getTop(), bb = bg.getBottom();
            int bw = bg.getWidth(), bh = bg.getHeight();

            View best = null;
            float bestOverlap = 0f;
            float bestDist = Float.MAX_VALUE;
            for (int j = 0; j < n; j++) {
                View c = rv.getChildAt(j);
                if (c == bg || isBackground(c)) continue;
                float overlapX = Math.min(br, c.getRight()) - Math.max(bl, c.getLeft());
                float overlapY = Math.min(bb, c.getBottom()) - Math.max(bt, c.getTop());
                if (overlapX <= 0 || overlapY <= 0) continue;
                float overlap = overlapX * overlapY;
                float dist = Math.abs((c.getLeft() + c.getWidth() / 2f) - (bl + bw / 2f));
                if (overlap > bestOverlap || (overlap == bestOverlap && dist < bestDist)) {
                    bestOverlap = overlap;
                    bestDist = dist;
                    best = c;
                }
            }

            bg.setElevation(0f);
            if (best == null || bw <= 0 || bh <= 0) {
                bg.setVisibility(View.INVISIBLE);
                continue;
            }

            int cw = best.getWidth(), ch = best.getHeight();
            float cSx = best.getScaleX(), cSy = best.getScaleY();

            // pusat visual kartu (setelah transformasi) dalam koordinat rv
            float cCx = best.getLeft() + cw / 2f + best.getTranslationX();
            float cCy = best.getTop() + ch / 2f + best.getTranslationY();
            // pusat bg natural
            float bCx = bl + bw / 2f;
            float bCy = bt + bh / 2f;

            bg.setPivotX(bw / 2f);
            bg.setPivotY(bh / 2f);
            bg.setScaleX(cSx * cw / bw);
            bg.setScaleY(cSy * ch / bh);
            bg.setTranslationX(cCx - bCx);
            bg.setTranslationY(cCy - bCy);
            bg.setAlpha(best.getAlpha());
            bg.setZ(best.getZ() - 0.5f);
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
