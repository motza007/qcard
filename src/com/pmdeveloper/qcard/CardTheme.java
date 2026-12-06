package com.pmdeveloper.qcard;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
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
        if (light) return new ColorDrawable(Color.parseColor("#FAF8F5"));
        return new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.parseColor("#0C0B0A"), Color.parseColor("#141210")});
    }

    public static Drawable obsidianHero(Context ctx, int radiusDp) {
        GradientDrawable gd = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{Color.parseColor("#181615"), Color.parseColor("#292524"), Color.parseColor("#382817")});
        gd.setCornerRadius(dp(ctx, radiusDp));
        gd.setStroke(Math.max(1, dp(ctx, 1)), Color.parseColor("#44403C"));
        return gd;
    }

    public static Drawable sandBento(Context ctx, int radiusDp, boolean light) {
        GradientDrawable body = new GradientDrawable();
        body.setColor(light ? Color.parseColor("#F5EDE0") : Color.parseColor("#221C15"));
        body.setCornerRadius(dp(ctx, radiusDp));
        body.setStroke(Math.max(1, dp(ctx, 1)), light ? Color.parseColor("#E6D5BE") : Color.parseColor("#573C1A"));
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(Color.WHITE);
        mask.setCornerRadius(dp(ctx, radiusDp));
        return new RippleDrawable(ColorStateList.valueOf(Color.argb(28, 194, 120, 3)), body, mask);
    }

    public static Drawable surface(Context ctx, int radiusDp, boolean light, boolean interactive) {
        int rPx = dp(ctx, radiusDp);
        GradientDrawable body = new GradientDrawable();
        body.setColor(light ? Color.WHITE : Color.parseColor("#171513"));
        body.setCornerRadius(rPx);
        body.setStroke(Math.max(1, dp(ctx, 1)), hairline(light));
        if (!interactive) return body;
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(Color.WHITE);
        mask.setCornerRadius(rPx);
        int ripple = light ? Color.argb(20, 24, 22, 21) : Color.argb(28, 255, 255, 255);
        return new RippleDrawable(ColorStateList.valueOf(ripple), body, mask);
    }

    public static Drawable dockCapsule(Context ctx, boolean light) {
        int rPx = dp(ctx, 28);
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(light ? Color.parseColor("#FFFFFF") : Color.parseColor("#1C1917"));
        gd.setCornerRadius(rPx);
        gd.setStroke(Math.max(1, dp(ctx, 1)), light ? Color.parseColor("#E7E0D6") : Color.parseColor("#332D27"));
        return gd;
    }

    public static Drawable solidPill(Context ctx, int radiusDp, int fillColor) {
        int rPx = dp(ctx, radiusDp);
        GradientDrawable body = new GradientDrawable();
        body.setColor(fillColor);
        body.setCornerRadius(rPx);
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(Color.WHITE);
        mask.setCornerRadius(rPx);
        return new RippleDrawable(ColorStateList.valueOf(Color.argb(45, 255, 255, 255)), body, mask);
    }

    public static Drawable mutedPill(Context ctx, int radiusDp, boolean light) {
        int rPx = dp(ctx, radiusDp);
        GradientDrawable body = new GradientDrawable();
        body.setColor(light ? Color.parseColor("#F3EFE8") : Color.parseColor("#24201C"));
        body.setCornerRadius(rPx);
        body.setStroke(Math.max(1, dp(ctx, 1)), hairline(light));
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(Color.WHITE);
        mask.setCornerRadius(rPx);
        int ripple = light ? Color.argb(20, 24, 22, 21) : Color.argb(28, 255, 255, 255);
        return new RippleDrawable(ColorStateList.valueOf(ripple), body, mask);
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
