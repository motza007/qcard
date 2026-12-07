package com.pmdeveloper.qcard;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;

/**
 * Editorial Linen (#FAF8F5) / Obsidian Titanium (#0C0B0A) + Champagne Bronze (#C27803 / #F59E0B) design tokens.
 */
public final class CardTheme {
    public static final int BRONZE = Color.parseColor("#C27803");
    public static final int GOLD = Color.parseColor("#F59E0B");
    public static final int OBSIDIAN = Color.parseColor("#181615");
    public static final int VIP_AMBER = Color.parseColor("#D97706");
    public static final int CLIENT_INDIGO = Color.parseColor("#4F46E5");
    public static final int PARTNER_EMERALD = Color.parseColor("#059669");
    public static final int SUPPLIER_SLATE = Color.parseColor("#475569");
    public static final int LEAD_CORAL = Color.parseColor("#EA580C");

    private CardTheme() {}

    public static int dp(Context ctx, int v) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, ctx.getResources().getDisplayMetrics()));
    }

    public static int accent(boolean light) { return light ? BRONZE : GOLD; }
    public static int textPrimary(boolean light) { return light ? Color.parseColor("#181615") : Color.parseColor("#FAF8F5"); }
    public static int textMuted(boolean light) { return light ? Color.parseColor("#78716C") : Color.parseColor("#A8A095"); }
    public static int hairline(boolean light) { return light ? Color.parseColor("#E7E2DA") : Color.parseColor("#2A2622"); }

    public static int tagColor(String tag) {
        if ("VIP".equals(tag)) return VIP_AMBER;
        if ("Partner".equals(tag)) return PARTNER_EMERALD;
        if ("Supplier".equals(tag)) return SUPPLIER_SLATE;
        if ("Lead".equals(tag)) return LEAD_CORAL;
        return CLIENT_INDIGO;
    }

    public static Drawable canvasBackdrop(boolean light) {
        return new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                light
                        ? new int[]{Color.parseColor("#FDF4EC"), Color.parseColor("#F5E8FA"), Color.parseColor("#EAE7FE")}
                        : new int[]{Color.parseColor("#110F18"), Color.parseColor("#1B1526"), Color.parseColor("#231914")});
    }

    private static Drawable smoothLayered(Context ctx, int radiusDp, GradientDrawable.Orientation orient, int[] fills, int sheenCol) {
        int r = dp(ctx, radiusDp);
        GradientDrawable body = new GradientDrawable(orient, fills);
        body.setCornerRadius(r);
        GradientDrawable sheen = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{sheenCol, Color.TRANSPARENT, Color.TRANSPARENT});
        sheen.setCornerRadius(r);
        return new LayerDrawable(new Drawable[]{body, sheen});
    }

    public static Drawable obsidianHero(Context ctx, int radiusDp) {
        return smoothLayered(ctx, radiusDp, GradientDrawable.Orientation.TL_BR,
                new int[]{Color.parseColor("#231F20"), Color.parseColor("#2D2624"), Color.parseColor("#3E2C1A")},
                Color.parseColor("#34FFFFFF"));
    }

    public static Drawable sandBento(Context ctx, int radiusDp, boolean light) {
        Drawable body = smoothLayered(ctx, radiusDp, GradientDrawable.Orientation.TL_BR,
                light
                        ? new int[]{Color.parseColor("#F2FBF0E4"), Color.parseColor("#E6F6E4CE")}
                        : new int[]{Color.parseColor("#E62A2218"), Color.parseColor("#DE201912")},
                light ? Color.parseColor("#66FFFFFF") : Color.parseColor("#24FFFFFF"));
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(Color.WHITE);
        mask.setCornerRadius(dp(ctx, radiusDp));
        return new RippleDrawable(ColorStateList.valueOf(Color.argb(28, 194, 120, 3)), body, mask);
    }

    public static Drawable surface(Context ctx, int radiusDp, boolean light, boolean interactive) {
        int r = Math.max(radiusDp, 16);
        int rPx = dp(ctx, r);
        Drawable body = smoothLayered(ctx, r, GradientDrawable.Orientation.TOP_BOTTOM,
                light
                        ? new int[]{Color.parseColor("#EEFFFFFF"), Color.parseColor("#D6FBF5F1"), Color.parseColor("#CCF5EDE8")}
                        : new int[]{Color.parseColor("#E225202C"), Color.parseColor("#DA1C1822"), Color.parseColor("#D616131B")},
                light ? Color.parseColor("#6EFFFFFF") : Color.parseColor("#24FFFFFF"));
        if (!interactive) return body;
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(Color.WHITE);
        mask.setCornerRadius(rPx);
        int ripple = light ? Color.argb(20, 24, 22, 21) : Color.argb(28, 255, 255, 255);
        return new RippleDrawable(ColorStateList.valueOf(ripple), body, mask);
    }

    public static Drawable modalSurface(Context ctx, int radiusDp, boolean light) {
        return smoothLayered(ctx, Math.max(radiusDp, 24), GradientDrawable.Orientation.TOP_BOTTOM,
                light
                        ? new int[]{Color.parseColor("#FAFFFFFF"), Color.parseColor("#F6FAF5F0"), Color.parseColor("#F2F3EBE5")}
                        : new int[]{Color.parseColor("#FA1B1822"), Color.parseColor("#F815121B"), Color.parseColor("#F6110E16")},
                light ? Color.parseColor("#58FFFFFF") : Color.parseColor("#22FFFFFF"));
    }

    public static Drawable dockCapsule(Context ctx, boolean light) {
        return smoothLayered(ctx, 28, GradientDrawable.Orientation.TOP_BOTTOM,
                light
                        ? new int[]{Color.parseColor("#EEFFFFFF"), Color.parseColor("#DCF7F2EE"), Color.parseColor("#CEF2EAE4")}
                        : new int[]{Color.parseColor("#EE211D28"), Color.parseColor("#EA191620"), Color.parseColor("#E6131018")},
                light ? Color.parseColor("#60FFFFFF") : Color.parseColor("#24FFFFFF"));
    }

    public static Drawable solidPill(Context ctx, int radiusDp, int fillColor) {
        int r = Math.max(radiusDp, 22);
        int rPx = dp(ctx, r);
        Drawable body = smoothLayered(ctx, r, GradientDrawable.Orientation.TL_BR,
                new int[]{fillColor, fillColor, Color.argb(250,
                        Math.max(0, Color.red(fillColor) - 24),
                        Math.max(0, Color.green(fillColor) - 24),
                        Math.max(0, Color.blue(fillColor) - 18))},
                Color.parseColor("#44FFFFFF"));
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(Color.WHITE);
        mask.setCornerRadius(rPx);
        return new RippleDrawable(ColorStateList.valueOf(Color.argb(45, 255, 255, 255)), body, mask);
    }

    public static Drawable mutedPill(Context ctx, int radiusDp, boolean light) {
        int r = Math.max(radiusDp, 22);
        int rPx = dp(ctx, r);
        Drawable body = smoothLayered(ctx, r, GradientDrawable.Orientation.TOP_BOTTOM,
                light
                        ? new int[]{Color.parseColor("#F2FFFFFF"), Color.parseColor("#DCF6EFE9"), Color.parseColor("#CCEFE4DC")}
                        : new int[]{Color.parseColor("#DE2A2530"), Color.parseColor("#D6211D26"), Color.parseColor("#CE1A171E")},
                light ? Color.parseColor("#64FFFFFF") : Color.parseColor("#22FFFFFF"));
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(Color.WHITE);
        mask.setCornerRadius(rPx);
        int ripple = light ? Color.argb(20, 24, 22, 21) : Color.argb(28, 255, 255, 255);
        return new RippleDrawable(ColorStateList.valueOf(ripple), body, mask);
    }

    public static void applyButtonDepth(View v, boolean primary, boolean light) {
        v.setElevation(dp(v.getContext(), primary ? 11 : 8));
        if (Build.VERSION.SDK_INT >= 28) {
            int sc = primary
                    ? Color.parseColor("#66C27803")
                    : (light ? Color.parseColor("#42A8A095") : Color.parseColor("#6600000A"));
            v.setOutlineAmbientShadowColor(sc);
            v.setOutlineSpotShadowColor(sc);
        }
    }

    public static void attachPressScale(View v) {
        v.setOnTouchListener((view, ev) -> {
            int act = ev.getActionMasked();
            if (act == MotionEvent.ACTION_DOWN) {
                view.animate().scaleX(0.975f).scaleY(0.975f).setDuration(100).start();
            } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
                view.animate().scaleX(1f).scaleY(1f).setDuration(160).start();
            }
            return false;
        });
    }

    public static Drawable tintBadge(Context ctx, int radiusDp, boolean light, int tint) {
        int rPx = dp(ctx, radiusDp);
        GradientDrawable gd = new GradientDrawable();
        int cr = Color.red(tint), cg = Color.green(tint), cb = Color.blue(tint);
        int base = light ? Color.WHITE : Color.parseColor("#171513");
        gd.setColor(blendOver(base, cr, cg, cb, light ? 0.13f : 0.24f));
        gd.setCornerRadius(rPx);
        return gd;
    }

    public static Drawable stripeDrawable(Context ctx, int color) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(color);
        gd.setCornerRadius(dp(ctx, 3));
        return gd;
    }

    public static ImageView vectorIcon(Context ctx, int resId, int sizeDp, int tintColor) {
        ImageView iv = new ImageView(ctx);
        iv.setImageResource(resId);
        iv.setColorFilter(tintColor);
        int px = dp(ctx, sizeDp);
        iv.setLayoutParams(new LinearLayout.LayoutParams(px, px));
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        return iv;
    }

    private static int blendOver(int base, int r, int g, int b, float a) {
        int br = Color.red(base), bg = Color.green(base), bb = Color.blue(base);
        return Color.rgb(
                Math.round(br * (1f - a) + r * a),
                Math.round(bg * (1f - a) + g * a),
                Math.round(bb * (1f - a) + b * a));
    }
}
