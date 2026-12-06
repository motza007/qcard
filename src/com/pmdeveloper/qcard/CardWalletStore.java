package com.pmdeveloper.qcard;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Private on-device CRM wallet storing scanned business cards, attached photos, user's own My Card,
 * and exporting 10-column CRM Excel (.xlsx) or UTF-8 vCard (.vcf).
 */
public final class CardWalletStore {
    private static final String PREFS = "qcard_wallet_prefs";
    private static final String KEY_CARDS = "cards_json";
    private static final String KEY_MY_CARD = "my_card_json";

    private CardWalletStore() {}

    public static List<CardRecord> list(Context ctx) {
        List<CardRecord> out = new ArrayList<>();
        if (ctx == null) return out;
        String raw = ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY_CARDS, "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                out.add(fromJson(o, String.valueOf(i)));
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    public static void add(Context ctx, CardRecord c) {
        List<CardRecord> all = list(ctx);
        all.add(0, c);
        saveAll(ctx, all);
    }

    public static void update(Context ctx, CardRecord updated) {
        if (ctx == null || updated == null || updated.id == null) return;
        List<CardRecord> all = list(ctx);
        boolean found = false;
        for (int i = 0; i < all.size(); i++) {
            if (updated.id.equals(all.get(i).id)) {
                all.set(i, updated);
                found = true;
                break;
            }
        }
        if (!found) all.add(0, updated);
        saveAll(ctx, all);
    }

    public static void deleteById(Context ctx, String id) {
        List<CardRecord> all = list(ctx);
        for (CardRecord c : all) {
            if (id != null && id.equals(c.id)) deleteImageQuietly(c.imagePath);
        }
        all.removeIf(x -> id != null && id.equals(x.id));
        saveAll(ctx, all);
    }

    public static void clear(Context ctx) {
        for (CardRecord c : list(ctx)) deleteImageQuietly(c.imagePath);
        saveAll(ctx, new ArrayList<>());
    }

    public static CardRecord getMyCard(Context ctx) {
        if (ctx != null) {
            String raw = ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .getString(KEY_MY_CARD, "");
            if (raw != null && !raw.isEmpty()) {
                try {
                    return fromJson(new JSONObject(raw), "my_card");
                } catch (Exception ignored) {}
            }
        }
        CardRecord def = new CardRecord();
        def.id = "my_card";
        def.fullName = AppLang.isThai(ctx) ? "ชื่อ-นามสกุลของคุณ" : "Your Name";
        def.jobTitle = AppLang.isThai(ctx) ? "ตำแหน่งงาน / เจ้าของธุรกิจ" : "Founder / Executive";
        def.company = AppLang.isThai(ctx) ? "บริษัท / ร้านค้าของคุณ" : "Your Company";
        def.phone = "+66 80 000 0000";
        def.email = "hello@yourcompany.com";
        def.lineId = "@yourbrand";
        def.website = "https://yourcompany.com";
        def.address = "";
        def.tagKey = "VIP";
        def.note = "";
        def.detailText = "";
        def.imagePath = "";
        return def;
    }

    public static void saveMyCard(Context ctx, CardRecord card) {
        if (ctx == null || card == null) return;
        ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(KEY_MY_CARD, toJson(card).toString()).apply();
    }

    public static List<CardRecord> filter(List<CardRecord> all, String tag, String query) {
        List<CardRecord> out = new ArrayList<>();
        String q = query != null ? query.trim().toLowerCase(Locale.US) : "";
        for (CardRecord c : all) {
            if (tag != null && !"ALL".equals(tag) && !tag.equals(c.tagKey)) continue;
            if (!q.isEmpty()) {
                String hay = (safe(c.fullName) + " " + safe(c.jobTitle) + " " + safe(c.company)
                        + " " + safe(c.phone) + " " + safe(c.email) + " " + safe(c.lineId)
                        + " " + safe(c.note)).toLowerCase(Locale.US);
                if (!hay.contains(q)) continue;
            }
            out.add(c);
        }
        return out;
    }

    public static int countHotTags(List<CardRecord> all) {
        int n = 0;
        for (CardRecord c : all) {
            if ("VIP".equals(c.tagKey) || "Lead".equals(c.tagKey)) n++;
        }
        return n;
    }

    public static String saveCardImage(Context ctx, File srcFile, String cardId) {
        if (ctx == null || srcFile == null || !srcFile.exists()) return "";
        String safeId = (cardId != null && !cardId.trim().isEmpty())
                ? cardId.trim().replaceAll("[^A-Za-z0-9_-]", "")
                : String.valueOf(System.currentTimeMillis());
        File dir = new File(ctx.getApplicationContext().getFilesDir(), "cards");
        if (!dir.exists()) dir.mkdirs();
        File dst = new File(dir, "card_" + safeId + ".jpg");

        Bitmap bmp = null;
        try {
            BitmapFactory.Options b = new BitmapFactory.Options();
            b.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(srcFile.getAbsolutePath(), b);
            if (b.outWidth <= 0 || b.outHeight <= 0) return "";
            int sample = 1;
            int maxDim = Math.max(b.outWidth, b.outHeight);
            while (maxDim / sample > 1440) sample *= 2;
            BitmapFactory.Options dec = new BitmapFactory.Options();
            dec.inSampleSize = sample;
            bmp = BitmapFactory.decodeFile(srcFile.getAbsolutePath(), dec);
            if (bmp == null) return "";
            int rot = readExifRotation(srcFile.getAbsolutePath());
            if (rot != 0) {
                Matrix m = new Matrix();
                m.postRotate(rot);
                Bitmap rotated = Bitmap.createBitmap(bmp, 0, 0, bmp.getWidth(), bmp.getHeight(), m, true);
                if (rotated != bmp) { bmp.recycle(); bmp = rotated; }
            }
            if (Math.max(bmp.getWidth(), bmp.getHeight()) > 1440) {
                float sc = 1440f / Math.max(bmp.getWidth(), bmp.getHeight());
                Bitmap scaled = Bitmap.createScaledBitmap(bmp,
                        Math.max(1, Math.round(bmp.getWidth() * sc)),
                        Math.max(1, Math.round(bmp.getHeight() * sc)), true);
                if (scaled != bmp) { bmp.recycle(); bmp = scaled; }
            }
            try (FileOutputStream fos = new FileOutputStream(dst)) {
                bmp.compress(Bitmap.CompressFormat.JPEG, 84, fos);
                fos.flush();
            }
            return dst.getAbsolutePath();
        } catch (Throwable ignored) {
            return "";
        } finally {
            if (bmp != null && !bmp.isRecycled()) bmp.recycle();
        }
    }

    private static int readExifRotation(String path) {
        try {
            ExifInterface exif = new ExifInterface(path);
            int o = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            if (o == ExifInterface.ORIENTATION_ROTATE_90) return 90;
            if (o == ExifInterface.ORIENTATION_ROTATE_180) return 180;
            if (o == ExifInterface.ORIENTATION_ROTATE_270) return 270;
        } catch (Throwable ignored) {}
        return 0;
    }

    private static void deleteImageQuietly(String imagePath) {
        if (imagePath == null || imagePath.isEmpty()) return;
        try {
            File f = new File(imagePath);
            if (f.exists()) f.delete();
        } catch (Throwable ignored) {}
    }

    public static TableGrid toTableGrid(Context ctx, List<CardRecord> items) {
        List<List<String>> rows = new ArrayList<>();
        rows.add(java.util.Arrays.asList(
                AppLang.t(ctx, "Full Name"),
                AppLang.t(ctx, "Job Title"),
                AppLang.t(ctx, "Company"),
                AppLang.t(ctx, "Tag"),
                AppLang.t(ctx, "Phone"),
                AppLang.t(ctx, "Email"),
                AppLang.t(ctx, "LINE ID"),
                AppLang.t(ctx, "Website"),
                AppLang.t(ctx, "Address"),
                AppLang.t(ctx, "Note")
        ));
        for (CardRecord c : items) {
            rows.add(java.util.Arrays.asList(
                    safe(c.fullName), safe(c.jobTitle), safe(c.company),
                    AppLang.t(ctx, safe(c.tagKey).isEmpty() ? "Client" : c.tagKey),
                    safe(c.phone), safe(c.email), safe(c.lineId),
                    safe(c.website), safe(c.address), safe(c.note)
            ));
        }
        return new TableGrid("qcard-contacts", "QCard_Contacts", true, System.currentTimeMillis(), rows);
    }

    public static String toAllVCards(List<CardRecord> items) {
        StringBuilder sb = new StringBuilder();
        for (CardRecord c : items) {
            sb.append(VCardQrHelper.toVCard(c)).append("\r\n");
        }
        return sb.toString();
    }

    private static String safe(String s) { return s != null ? s : ""; }

    private static CardRecord fromJson(JSONObject o, String fallbackId) {
        CardRecord c = new CardRecord();
        c.id = o.optString("id", fallbackId);
        c.fullName = o.optString("fullName", "Contact");
        c.jobTitle = o.optString("jobTitle", "");
        c.company = o.optString("company", "");
        c.phone = o.optString("phone", "");
        c.email = o.optString("email", "");
        c.lineId = o.optString("lineId", "");
        c.website = o.optString("website", "");
        c.address = o.optString("address", "");
        c.tagKey = o.optString("tagKey", "Client");
        c.note = o.optString("note", "");
        c.detailText = BusinessCardParser.sanitizeStoredDetail(o.optString("detailText", ""));
        c.imagePath = o.optString("imagePath", "");
        c.createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis());
        return c;
    }

    private static JSONObject toJson(CardRecord c) {
        JSONObject o = new JSONObject();
        try {
            o.put("id", safe(c.id));
            o.put("fullName", safe(c.fullName));
            o.put("jobTitle", safe(c.jobTitle));
            o.put("company", safe(c.company));
            o.put("phone", safe(c.phone));
            o.put("email", safe(c.email));
            o.put("lineId", safe(c.lineId));
            o.put("website", safe(c.website));
            o.put("address", safe(c.address));
            o.put("tagKey", safe(c.tagKey).isEmpty() ? "Client" : c.tagKey);
            o.put("note", safe(c.note));
            o.put("detailText", safe(c.detailText));
            o.put("imagePath", safe(c.imagePath));
            o.put("createdAtMs", c.createdAtMs);
        } catch (Exception ignored) {
        }
        return o;
    }

    private static void saveAll(Context ctx, List<CardRecord> items) {
        if (ctx == null) return;
        JSONArray arr = new JSONArray();
        for (CardRecord c : items) arr.put(toJson(c));
        ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(KEY_CARDS, arr.toString()).apply();
    }
}
