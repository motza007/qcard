package com.pmdeveloper.qcard;

import android.content.Context;

import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * 1-tap EN/TH localization dictionary for QCard Business Card Wallet & Offline CRM.
 */
public final class AppLang {
    private static final String PREFS = "qcard_lang_prefs";
    private static final String KEY_LANG = "app_lang";
    public static final String EN = "en";
    public static final String TH = "th";

    private static volatile String cachedLang = null;
    private static final Map<String, String> EN_TO_TH;

    static {
        Map<String, String> m = new HashMap<>();
        m.put("Free %d/5 today", "ฟรีวันนี้ %d/5");
        m.put("Pro Active", "Pro พร้อมใช้งาน");
        m.put("Wallet", "กระเป๋านามบัตร");
        m.put("Scan Card", "สแกนนามบัตร");
        m.put("My Card", "นามบัตรฉัน");
        m.put("Search name, company, phone, LINE...", "ค้นหาชื่อ บริษัท เบอร์โทร หรือ LINE...");
        m.put("SAVED CARDS", "นามบัตรทั้งหมดในเครื่อง");
        m.put("VIP & LEADS", "ลูกค้าสำคัญ & ลีด");
        m.put("Excel", "Excel");
        m.put(".vcf", "vCard");
        m.put("Tap to filter", "แตะเพื่อกรองกลุ่ม VIP");
        m.put("Reading business card...", "กำลังอ่านข้อมูลนามบัตร...");
        m.put("No cards yet — tap + Scan Card below", "ยังไม่มีนามบัตร — กดปุ่ม + สแกนนามบัตร ด้านล่างได้เลย");
        m.put("No contacts match search", "ไม่พบรายชื่อที่ค้นหา");
        m.put("All", "ทั้งหมด");
        m.put("VIP", "VIP");
        m.put("Client", "ลูกค้า");
        m.put("Partner", "พาร์ทเนอร์");
        m.put("Supplier", "ซัพพลายเออร์");
        m.put("Lead", "ว่าที่ลูกค้า");

        m.put("Call", "โทรออก");
        m.put("Save Contact", "บันทึกลงมือถือ");
        m.put("Email", "ส่งอีเมล");
        m.put("Share .vcf", "แชร์ vCard (.vcf)");
        m.put("Scan Business Card", "สแกนนามบัตรใหม่");
        m.put("Take Card Photo", "ถ่ายรูปนามบัตร");
        m.put("Select Card Photo", "เลือกรูปนามบัตรในเครื่อง");
        m.put("Add Contact Manually", "เพิ่มรายชื่อเอง");

        m.put("Edit Card Details", "ตรวจสอบและบันทึกนามบัตร");
        m.put("Full Name", "ชื่อ-นามสกุล");
        m.put("Job Title", "ตำแหน่งงาน");
        m.put("Company", "บริษัท / องค์กร");
        m.put("Tag", "กลุ่มผู้ติดต่อ");
        m.put("Phone", "เบอร์โทรศัพท์");
        m.put("LINE ID", "LINE ID");
        m.put("Website", "เว็บไซต์");
        m.put("Address", "ที่อยู่");
        m.put("Note", "บันทึกช่วยจำ (เจอที่ไหน/คุยอะไร)");
        m.put("Card Details", "ข้อความจากนามบัตร");
        m.put("Attached Card Photo", "รูปนามบัตรจริงที่แนบ");
        m.put("Tap photo to zoom", "แตะรูปเพื่อขยายเต็มจอ");
        m.put("No photo attached", "ไม่มีรูปนามบัตรแนบ");
        m.put("Zoom 100%", "ซูม 100%");
        m.put("Fit Screen", "พอดีหน้าจอ");
        m.put("Save to Wallet", "บันทึกลงกระเป๋านามบัตร");
        m.put("Save Changes", "บันทึกการแก้ไข");
        m.put("Saved to wallet", "บันทึกนามบัตรเรียบร้อยแล้ว");

        m.put("YOUR DIGITAL CARD", "นามบัตรดิจิทัลของคุณ");
        m.put("Scan QR with any camera to save my contact instantly", "ให้คู่ค้าใช้กล้องสแกน QR เพื่อบันทึกรายชื่อทันที");
        m.put("Edit My Card", "แก้ไขนามบัตรของฉัน");
        m.put("My Card updated", "อัปเดตนามบัตรของคุณแล้ว");
        m.put("Clear All", "ล้างทั้งหมด");
        m.put("Edit", "แก้ไข");
        m.put("Delete", "ลบ");
        m.put("Close", "ปิด");
        m.put("Cancel", "ยกเลิก");
        m.put("Share CRM Excel", "แชร์ไฟล์รายชื่อ Excel");

        m.put("More & Settings", "เมนูเพิ่มเติม & ตั้งค่า");
        m.put("Switch to Obsidian Dark", "สลับเป็นธีม Obsidian Dark");
        m.put("Switch to Editorial Linen", "สลับเป็นธีม Editorial Linen");
        m.put("Language: English -> ไทย", "Language: English -> ไทย");
        m.put("ภาษา: ไทย -> English", "ภาษา: ไทย -> English");
        m.put("Unlock QCard Pro (%s Lifetime)", "ปลดล็อก QCard Pro (%s ตลอดชีพ)");
        m.put("QCard Pro Active (Unlimited)", "QCard Pro ใช้งานอยู่ (ไม่จำกัด)");
        m.put("Restore Purchase", "กู้คืนสิทธิ์การซื้อ (Restore Purchase)");
        m.put("Offline Card AI Engine", "ระบบอ่านนามบัตรออฟไลน์");
        m.put("Preparing offline Thai/EN card AI...", "กำลังเตรียมระบบ AI อ่านนามบัตร...");
        m.put("Thai/EN Business Card AI Ready 100%", "ระบบอ่านนามบัตรไทย-อังกฤษ พร้อม 100%");
        m.put("Failed to load AI model: %s", "โหลดโมเดลไม่สำเร็จ: %s");
        m.put("Contacts and card photos stay 100% on-device. Zero cloud uploads.", "รายชื่อและรูปนามบัตรเก็บในเครื่อง 100% ไม่อัปโหลดขึ้นคลาวด์");

        m.put("Exported Excel to Downloads/%s", "ส่งออก Excel ไปที่ Downloads/%s สำเร็จ");
        m.put("Exported vCard to Downloads/%s", "ส่งออก vCard ไปที่ Downloads/%s สำเร็จ");
        m.put("Export failed: %s", "ส่งออกไม่สำเร็จ: %s");
        m.put("Daily free limit (5/5) reached — Unlock Pro for unlimited scans", "ใช้ครบโควตาฟรีวันนี้ (5/5) — ปลดล็อก Pro เพื่อสแกนไม่จำกัด");
        m.put("No cards to export yet", "ยังไม่มีนามบัตรให้ส่งออก");
        m.put("Unlock QCard Pro (%s · One-Time)", "ปลดล็อก QCard Pro (%s · จ่ายครั้งเดียว)");
        m.put("Build your private executive network — unlimited offline card scans, CRM Excel & vCard exports.",
                "จัดการเครือข่ายคอนเนกชันส่วนตัวตลอดชีพ — สแกนไม่จำกัด พร้อมส่งออก CRM Excel & vCard");
        m.put("Unlimited daily business card scans (Thai + English)", "สแกนนามบัตรไทย-อังกฤษได้ไม่จำกัดต่อวัน");
        m.put("One-tap CRM Excel (.xlsx) & bulk vCard (.vcf) export", "ส่งออกไฟล์รายชื่อ CRM Excel (.xlsx) และ vCard (.vcf) ครบชุด");
        m.put("100% on-device contact & photo vault with zero cloud leaks", "ข้อมูลติดต่อและรูปนามบัตรเก็บในเครื่อง 100%");
        m.put("Unlock Forever (%s)", "ปลดล็อกถาวร (%s)");
        m.put("Checking Play Store...", "กำลังเชื่อมต่อ Google Play...");
        m.put("Purchase completed — QCard Pro is active!", "ชำระเงินสำเร็จ — เปิดใช้งาน QCard Pro แล้ว!");
        m.put("Purchase restored — QCard Pro is active!", "กู้คืนสิทธิ์สำเร็จ — QCard Pro พร้อมใช้งาน!");
        m.put("No previous QCard Pro purchase found on this Google account", "ไม่พบประวัติการซื้อ QCard Pro ในบัญชี Google นี้");
        m.put("Play Store unavailable offline — check connection to buy or restore", "ไม่สามารถเชื่อมต่อ Google Play — ตรวจสอบอินเทอร์เน็ตเมื่อซื้อหรือกู้คืนสิทธิ์");
        m.put("Camera permission is required to scan a business card", "ต้องอนุญาตใช้กล้องก่อนถ่ายรูปนามบัตร");
        m.put("Could not read business card image", "ไม่สามารถอ่านรูปนามบัตรได้");
        m.put("Add Photo / Logo", "ใส่รูปโปรไฟล์ / โลโก้");
        m.put("Change Photo", "เปลี่ยนรูป / โลโก้");
        m.put("Remove Photo", "ลบรูปออก");
        m.put("Share Card Image", "แชร์รูปนามบัตร");
        m.put("Profile photo updated", "อัปเดตรูปนามบัตรแล้ว");
        m.put("Watch Ad for +2 Free Credits", "ดูโฆษณาสั้น รับเพิ่ม +2 ครั้งฟรี");
        m.put("Earned +2 free credits!", "รับสิทธิ์เพิ่มฟรี +2 ครั้งแล้ว!");
        m.put("Ad loading... please try again in a moment", "กำลังโหลดโฆษณา กรุณาลองอีกครั้งสักครู่");
        EN_TO_TH = Collections.unmodifiableMap(m);
    }

    private AppLang() {}

    public static String getLang(Context ctx) {
        if (cachedLang != null) return cachedLang;
        if (ctx == null) return EN;
        String saved = ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_LANG, null);
        if (EN.equals(saved) || TH.equals(saved)) {
            cachedLang = saved;
            return saved;
        }
        cachedLang = "th".equalsIgnoreCase(Locale.getDefault().getLanguage()) ? TH : EN;
        return cachedLang;
    }

    public static boolean isThai(Context ctx) {
        return TH.equals(getLang(ctx));
    }

    public static void toggle(Context ctx) {
        String next = isThai(ctx) ? EN : TH;
        cachedLang = next;
        if (ctx != null) {
            ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .edit().putString(KEY_LANG, next).apply();
        }
    }

    public static String t(Context ctx, String enKey) {
        if (!isThai(ctx)) return enKey;
        String th = EN_TO_TH.get(enKey);
        return th != null ? th : enKey;
    }

    public static String tf(Context ctx, String enKey, Object... args) {
        return String.format(isThai(ctx) ? Locale.forLanguageTag("th") : Locale.US, t(ctx, enKey), args);
    }
}
