package com.pmdeveloper.qcard;

import android.graphics.Bitmap;
import android.graphics.Color;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

import java.util.EnumMap;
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
