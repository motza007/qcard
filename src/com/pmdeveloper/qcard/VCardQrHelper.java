package com.pmdeveloper.qcard;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.text.TextPaint;
import android.text.TextUtils;
import android.util.Base64;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * Generates RFC-compliant UTF-8 vCard 3.0 strings and crisp QR code Bitmaps using ZXing Core.
 */
public final class VCardQrHelper {
    private VCardQrHelper() {}

    public static String toVCard(CardRecord c) {
        if (c == null) return "";
        StringBuilder sb = new StringBuilder();
        sb.append("BEGIN:VCARD\r\n");
        sb.append("VERSION:3.0\r\n");
        sb.append("FN;CHARSET=UTF-8:").append(esc(c.fullName)).append("\r\n");
        sb.append("N;CHARSET=UTF-8:").append(esc(c.fullName)).append(";;;;\r\n");
        if (notEmpty(c.company)) sb.append("ORG;CHARSET=UTF-8:").append(esc(c.company)).append("\r\n");
        if (notEmpty(c.jobTitle)) sb.append("TITLE;CHARSET=UTF-8:").append(esc(c.jobTitle)).append("\r\n");
        if (notEmpty(c.phone)) sb.append("TEL;TYPE=CELL,VOICE:").append(esc(c.phone)).append("\r\n");
        if (notEmpty(c.email)) sb.append("EMAIL;TYPE=WORK,INTERNET:").append(esc(c.email)).append("\r\n");
        if (notEmpty(c.website)) sb.append("URL:").append(esc(c.website)).append("\r\n");
        if (notEmpty(c.address)) sb.append("ADR;TYPE=WORK;CHARSET=UTF-8:;;").append(esc(c.address)).append(";;;;\r\n");
        StringBuilder note = new StringBuilder();
        if (notEmpty(c.lineId)) note.append("LINE: ").append(c.lineId);
        if (notEmpty(c.note)) {
            if (note.length() > 0) note.append(" | ");
            note.append(c.note);
        }
        if (note.length() > 0) sb.append("NOTE;CHARSET=UTF-8:").append(esc(note.toString())).append("\r\n");
        sb.append("END:VCARD");
        return sb.toString();
    }

    /**
     * Produces a vCard 3.0 payload with an embedded 160x160 JPEG photo for .vcf contact sharing.
     * QR code generation must continue calling toVCard(c) to remain fast and scannable.
     */
    public static String toVCardWithPhoto(CardRecord c) {
        String base = toVCard(c);
        if (base.isEmpty() || c == null || !notEmpty(c.imagePath)) return base;
        Bitmap sq = decodeCenterCroppedSquare(c.imagePath, 160);
        if (sq == null) return base;
        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            sq.compress(Bitmap.CompressFormat.JPEG, 72, baos);
            String b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP);
            int idx = base.lastIndexOf("END:VCARD");
            if (idx >= 0) {
                return base.substring(0, idx)
                        + "PHOTO;ENCODING=b;TYPE=JPEG:" + b64 + "\r\n"
                        + base.substring(idx);
            }
            return base;
        } catch (Throwable ignored) {
            return base;
        } finally {
            if (!sq.isRecycled()) sq.recycle();
        }
    }

    /**
     * Renders a 1200x680 Obsidian Titanium & Champagne Gold digital business card PNG with live vCard QR.
     */
    public static Bitmap renderShareCardBitmap(CardRecord me) {
        final int W = 1200;
        final int H = 680;
        Bitmap out = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(out);

        Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        bgPaint.setColor(Color.parseColor("#181615"));
        cv.drawRect(0, 0, W, H, bgPaint);

        RectF frame = new RectF(18, 18, W - 18, H - 18);
        Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(4f);
        borderPaint.setColor(Color.parseColor("#F59E0B"));
        cv.drawRoundRect(frame, 36f, 36f, borderPaint);

        // Left column: Rounded Avatar (or Monogram fallback) + Typography
        float avX = 64f, avY = 64f, avSz = 132f;
        RectF avRect = new RectF(avX, avY, avX + avSz, avY + avSz);
        Bitmap avatarBmp = (me != null && notEmpty(me.imagePath)) ? decodeCenterCroppedSquare(me.imagePath, 264) : null;
        if (avatarBmp != null) {
            int save = cv.save();
            Path clip = new Path();
            clip.addRoundRect(avRect, 26f, 26f, Path.Direction.CW);
            cv.clipPath(clip);
            cv.drawBitmap(avatarBmp, null, avRect, new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG));
            cv.restoreToCount(save);
            if (!avatarBmp.isRecycled()) avatarBmp.recycle();
        } else {
            Paint badgeBg = new Paint(Paint.ANTI_ALIAS_FLAG);
            badgeBg.setColor(Color.parseColor("#2A2218"));
            cv.drawRoundRect(avRect, 26f, 26f, badgeBg);

            Paint initPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            initPaint.setColor(Color.parseColor("#F59E0B"));
            initPaint.setTypeface(Typeface.DEFAULT_BOLD);
            initPaint.setTextSize(46f);
            initPaint.setTextAlign(Paint.Align.CENTER);
            String ini = extractInitials(me != null ? me.fullName : "");
            Paint.FontMetrics fm = initPaint.getFontMetrics();
            cv.drawText(ini, avRect.centerX(), avRect.centerY() - (fm.ascent + fm.descent) / 2f, initPaint);
        }
        Paint avStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        avStroke.setStyle(Paint.Style.STROKE);
        avStroke.setStrokeWidth(3f);
        avStroke.setColor(Color.parseColor("#F59E0B"));
        cv.drawRoundRect(avRect, 26f, 26f, avStroke);

        float textLeft = 64f;
        float textMaxW = 660f;
        TextPaint kickerPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        kickerPaint.setColor(Color.parseColor("#F59E0B"));
        kickerPaint.setTypeface(Typeface.DEFAULT_BOLD);
        kickerPaint.setTextSize(22f);
        kickerPaint.setLetterSpacing(0.10f);
        cv.drawText("YOUR DIGITAL CARD", textLeft, 246f, kickerPaint);

        String nameStr = (me != null && notEmpty(me.fullName)) ? me.fullName.trim() : "QCard Executive";
        TextPaint namePaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        namePaint.setColor(Color.WHITE);
        namePaint.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
        namePaint.setTextSize(46f);
        CharSequence nameClip = TextUtils.ellipsize(nameStr, namePaint, textMaxW, TextUtils.TruncateAt.END);
        cv.drawText(nameClip, 0, nameClip.length(), textLeft, 306f, namePaint);

        String rolePart = me != null && notEmpty(me.jobTitle) ? me.jobTitle.trim() : "";
        String compPart = me != null && notEmpty(me.company) ? me.company.trim() : "";
        String subStr = !rolePart.isEmpty() && !compPart.isEmpty()
                ? rolePart + " · " + compPart
                : (!rolePart.isEmpty() ? rolePart : compPart);
        if (!subStr.isEmpty()) {
            TextPaint subPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
            subPaint.setColor(Color.parseColor("#D6CFC5"));
            subPaint.setTextSize(27f);
            CharSequence subClip = TextUtils.ellipsize(subStr, subPaint, textMaxW, TextUtils.TruncateAt.END);
            cv.drawText(subClip, 0, subClip.length(), textLeft, 354f, subPaint);
        }

        TextPaint infoPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        infoPaint.setColor(Color.parseColor("#FAF8F5"));
        infoPaint.setTextSize(25f);
        float y = 432f;
        if (me != null) {
            String[] lines = {
                    notEmpty(me.phone) ? me.phone.trim() : "",
                    notEmpty(me.email) ? me.email.trim() : "",
                    notEmpty(me.lineId) ? "LINE: " + me.lineId.trim() : "",
                    notEmpty(me.website) ? me.website.trim() : ""
            };
            for (String ln : lines) {
                if (ln.isEmpty()) continue;
                CharSequence lc = TextUtils.ellipsize(ln, infoPaint, textMaxW, TextUtils.TruncateAt.END);
                cv.drawText(lc, 0, lc.length(), textLeft, y, infoPaint);
                y += 44f;
            }
        }

        // Right column: White QR container + caption
        RectF qrBox = new RectF(770f, 118f, 1136f, 520f);
        Paint whitePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        whitePaint.setColor(Color.WHITE);
        cv.drawRoundRect(qrBox, 28f, 28f, whitePaint);

        Bitmap qr = createQrBitmap(toVCard(me), 320, Color.parseColor("#181615"), Color.WHITE);
        if (qr != null) {
            RectF dstQr = new RectF(793f, 141f, 1113f, 461f);
            cv.drawBitmap(qr, null, dstQr, new Paint(Paint.ANTI_ALIAS_FLAG));
            if (!qr.isRecycled()) qr.recycle();
        }
        Paint capPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        capPaint.setColor(Color.parseColor("#57534E"));
        capPaint.setTextSize(20f);
        capPaint.setTypeface(Typeface.DEFAULT_BOLD);
        capPaint.setTextAlign(Paint.Align.CENTER);
        cv.drawText("Scan QR to save contact", qrBox.centerX(), 496f, capPaint);

        return out;
    }

    private static Bitmap decodeCenterCroppedSquare(String path, int targetSize) {
        if (!notEmpty(path) || targetSize <= 0) return null;
        File f = new File(path);
        if (!f.exists()) return null;
        Bitmap decoded = null;
        try {
            BitmapFactory.Options b = new BitmapFactory.Options();
            b.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, b);
            if (b.outWidth <= 0 || b.outHeight <= 0) return null;
            int sample = 1;
            int minSide = Math.min(b.outWidth, b.outHeight);
            while (minSide / sample > targetSize * 2) sample *= 2;
            BitmapFactory.Options dec = new BitmapFactory.Options();
            dec.inSampleSize = sample;
            decoded = BitmapFactory.decodeFile(path, dec);
            if (decoded == null) return null;
            int w = decoded.getWidth();
            int h = decoded.getHeight();
            int side = Math.min(w, h);
            int sx = (w - side) / 2;
            int sy = (h - side) / 2;
            Bitmap square = Bitmap.createBitmap(decoded, sx, sy, side, side);
            if (square != decoded) { decoded.recycle(); decoded = null; }
            if (side == targetSize) return square;
            Bitmap scaled = Bitmap.createScaledBitmap(square, targetSize, targetSize, true);
            if (scaled != square) square.recycle();
            return scaled;
        } catch (Throwable ignored) {
            if (decoded != null && !decoded.isRecycled()) decoded.recycle();
            return null;
        }
    }

    private static String extractInitials(String name) {
        if (!notEmpty(name)) return "QC";
        String clean = name.replaceFirst("^(คุณ|นาย|นางสาว|นาง|ดร\\.|Mr\\.|Ms\\.|Dr\\.)\\s*", "").trim();
        if (clean.isEmpty()) clean = name.trim();
        String[] parts = clean.split("\\s+");
        if (parts.length >= 2 && !parts[0].isEmpty() && !parts[1].isEmpty()) {
            return ("" + parts[0].charAt(0) + parts[1].charAt(0)).toUpperCase(Locale.US);
        }
        return clean.length() >= 2 ? clean.substring(0, 2).toUpperCase(Locale.US) : clean.toUpperCase(Locale.US);
    }

    public static Bitmap createQrBitmap(String payload, int sizePx, int darkColor, int lightColor) {
        if (payload == null || payload.isEmpty()) return null;
        try {
            Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
            hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
            hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
            hints.put(EncodeHintType.MARGIN, 1);
            BitMatrix matrix = new QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, sizePx, sizePx, hints);
            int w = matrix.getWidth();
            int h = matrix.getHeight();
            int[] pixels = new int[w * h];
            for (int y = 0; y < h; y++) {
                int row = y * w;
                for (int x = 0; x < w; x++) {
                    pixels[row + x] = matrix.get(x, y) ? darkColor : lightColor;
                }
            }
            Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            bmp.setPixels(pixels, 0, w, 0, 0, w, h);
            return bmp;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static boolean notEmpty(String s) {
        return s != null && !s.trim().isEmpty();
    }

    private static String esc(String s) {
        return s == null ? "" : s.replace("\\", "\\\\").replace(";", "\\;").replace("\n", " ").trim();
    }
}
