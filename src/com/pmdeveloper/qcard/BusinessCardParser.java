package com.pmdeveloper.qcard;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Offline Thai/EN business card analyzer combining QTensor OpenThai 2.2 Text OCR
 * and OpenThai 2.0 NLP Lite entities. Strictly produces clean human-readable output (KAIZEN-016).
 */
public final class BusinessCardParser {
    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "([A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,})");
    private static final Pattern URL_PATTERN = Pattern.compile(
            "((?:https?://|www\\.)[A-Za-z0-9.-]+\\.[A-Za-z]{2,}(?:/[\\w./?%&=-]*)?)",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern DOMAIN_FALLBACK = Pattern.compile(
            "\\b([A-Za-z0-9-]+\\.(?:co\\.th|ac\\.th|or\\.th|com|net|io|org))\\b",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern PHONE_PATTERN = Pattern.compile(
            "((?:\\+66[\\s\\-]?|0)[2-9](?:[\\s\\-]?\\d){7,8})");
    private static final Pattern LINE_PATTERN = Pattern.compile(
            "(?:LINE\\s*(?:ID|Official)?|Line\\s*ID)[:\\s]*(@?[A-Za-z0-9._\\-]{3,32})",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern BBOX_COMMENT_PATTERN = Pattern.compile("<!--[\\s\\S]*?-->");
    private static final Pattern JSON_TEXT_FALLBACK = Pattern.compile("\"text\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"");
    private static final Pattern NOISE_PREFIX_TITLE = Pattern.compile(
            "^[A-Za-z0-9]{1,5}\\s+(?=(?:คุณ|นาย|นางสาว|นาง|ดร\\.|บริษัท|หจก\\.))");

    private static final String[] TITLE_KEYWORDS = {
            "chief executive", "ceo", "cto", "cfo", "coo", "managing director", "director",
            "founder", "co-founder", "manager", "head of", "lead", "consultant", "engineer",
            "architect", "executive", "representative", "sales", "marketing", "specialist",
            "กรรมการผู้จัดการ", "กรรมการ", "ผู้จัดการ", "ผู้อำนวยการ", "หัวหน้า", "ฝ่ายขาย",
            "การตลาด", "วิศวกร", "ที่ปรึกษา", "ผู้ก่อตั้ง", "ตัวแทนจำหน่าย", "เจ้าหน้าที่"
    };

    private BusinessCardParser() {}

    public static CardRecord parse(String rawOcr) {
        return parse(rawOcr, "", "");
    }

    public static CardRecord parse(String rawOcr, String nlpJson, String imagePath) {
        String cleanText = extractCleanOcrText(rawOcr);
        NlpSignals nlp = parseNlp(nlpJson);

        CardRecord c = new CardRecord();
        c.id = String.valueOf(System.currentTimeMillis());
        c.createdAtMs = System.currentTimeMillis();
        c.imagePath = imagePath != null ? imagePath : "";
        c.tagKey = "Client";
        c.note = "";
        c.detailText = cleanText;

        c.email = extractEmail(cleanText);
        c.website = extractWebsite(cleanText, c.email);
        c.phone = extractPhone(cleanText);
        c.lineId = extractLineId(cleanText);
        c.company = extractCompany(cleanText, nlp);
        c.jobTitle = extractJobTitle(cleanText, c.company);
        c.fullName = extractFullName(cleanText, nlp, c);
        c.address = extractAddress(cleanText, c);

        if (c.fullName.toLowerCase(Locale.US).contains("vip") || c.jobTitle.toLowerCase(Locale.US).contains("ceo")
                || c.jobTitle.contains("กรรมการผู้จัดการ") || c.jobTitle.toLowerCase(Locale.US).contains("director")
                || c.jobTitle.toLowerCase(Locale.US).contains("founder")) {
            c.tagKey = "VIP";
        }
        return c;
    }

    public static String extractCleanOcrText(String rawOutput) {
        if (rawOutput == null) return "";
        String trimmed = rawOutput.trim();
        if (trimmed.isEmpty()) return "";

        String extracted = trimmed;
        if (trimmed.startsWith("{")) {
            boolean parsedOk = false;
            try {
                JSONObject obj = new JSONObject(trimmed);
                String t = obj.optString("text", "").trim();
                if (t.isEmpty()) t = obj.optString("markdown", "").trim();
                if (!t.isEmpty()) {
                    extracted = t;
                    parsedOk = true;
                }
            } catch (Exception ignored) {
            }
            if (!parsedOk) {
                Matcher jm = JSON_TEXT_FALLBACK.matcher(trimmed);
                if (jm.find()) extracted = unescapeJsonString(jm.group(1));
            }
        }

        extracted = extracted.replace("\\r\\n", "\n").replace("\\n", "\n").replace("\\t", " ");
        extracted = BBOX_COMMENT_PATTERN.matcher(extracted).replaceAll(" ");
        extracted = extracted.replaceAll("(?m)^\\s*#{1,6}\\s*", "");
        extracted = extracted.replaceAll("(?m)^\\s*[-*_]{3,}\\s*$", "");
        extracted = extracted.replace("**", "").replace("__", "").replace("`", "").replace("|", " ");

        List<String> cleaned = new ArrayList<>();
        for (String line : extracted.split("\\r?\\n")) {
            String s = line.replaceAll("\\s+", " ").trim();
            if (s.isEmpty()) continue;
            s = NOISE_PREFIX_TITLE.matcher(s).replaceFirst("");
            if (s.isEmpty() || s.equalsIgnoreCase("qr") || s.equals("สแกน")) continue;
            cleaned.add(s);
        }
        String joined = String.join("\n", cleaned);
        return joined.length() > 800 ? joined.substring(0, 800) : joined;
    }

    public static String sanitizeStoredDetail(String stored) {
        if (stored == null) return "";
        String s = stored.trim();
        if (s.isEmpty()) return "";
        int nlpIdx = s.lastIndexOf("\n\nNLP:");
        if (nlpIdx >= 0) s = s.substring(0, nlpIdx).trim();
        if (s.startsWith("NLP:")) s = "";
        return extractCleanOcrText(s);
    }

    private static String unescapeJsonString(String s) {
        return s.replace("\\\"", "\"")
                .replace("\\/", "/")
                .replace("\\r\\n", "\n")
                .replace("\\n", "\n")
                .replace("\\t", " ")
                .replace("\\\\", "\\");
    }

    private static final class NlpSignals {
        final List<String> persons = new ArrayList<>();
        final List<String> orgs = new ArrayList<>();
        final List<String> locs = new ArrayList<>();
    }

    private static NlpSignals parseNlp(String nlpJson) {
        NlpSignals sig = new NlpSignals();
        if (nlpJson == null || nlpJson.trim().isEmpty()) return sig;
        try {
            JSONObject root = new JSONObject(nlpJson);
            if (!root.optBoolean("ok", false)) return sig;
            JSONArray arr = root.optJSONArray("entities");
            if (arr == null) return sig;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject eo = arr.optJSONObject(i);
                if (eo == null) continue;
                String lbl = eo.optString("label", "").trim().toUpperCase(Locale.US);
                String txt = eo.optString("text", "").trim();
                if (lbl.isEmpty() || txt.isEmpty()) continue;
                if ("PERSON".equals(lbl)) sig.persons.add(txt);
                else if ("ORGANIZATION".equals(lbl)) sig.orgs.add(txt);
                else if ("LOCATION".equals(lbl)) sig.locs.add(txt);
            }
        } catch (Exception ignored) {
        }
        return sig;
    }

    private static String extractEmail(String text) {
        Matcher m = EMAIL_PATTERN.matcher(text);
        return m.find() ? m.group(1).trim() : "";
    }

    private static String extractWebsite(String text, String email) {
        Matcher m = URL_PATTERN.matcher(text);
        if (m.find()) return m.group(1).trim();
        String scrubbed = email.isEmpty() ? text : text.replace(email, " ");
        Matcher dm = DOMAIN_FALLBACK.matcher(scrubbed);
        return dm.find() ? dm.group(1).trim() : "";
    }

    private static String extractPhone(String text) {
        Matcher m = PHONE_PATTERN.matcher(text);
        while (m.find()) {
            String p = m.group(1).replaceAll("\\s+", " ").trim();
            if (p.replaceAll("[^0-9]", "").length() >= 9) return p;
        }
        return "";
    }

    private static String extractLineId(String text) {
        Matcher m = LINE_PATTERN.matcher(text);
        if (m.find()) return m.group(1).trim();
        for (String line : text.split("\\r?\\n")) {
            String trimmed = line.trim();
            if (trimmed.startsWith("@") && trimmed.length() >= 4 && trimmed.length() <= 30 && !trimmed.contains(" ")) {
                return trimmed;
            }
        }
        return "";
    }

    private static String extractCompany(String text, NlpSignals nlp) {
        for (String line : text.split("\\r?\\n")) {
            String low = line.toLowerCase(Locale.US);
            if (line.contains("บริษัท") || line.contains("หจก.") || line.contains("ห้างหุ้นส่วน")
                    || low.contains("co., ltd") || low.contains("co.,ltd") || low.contains("ltd.")
                    || low.contains("corp") || low.contains("inc.") || low.contains("group")) {
                if (line.length() >= 3 && line.length() <= 64) return line.trim();
            }
        }
        if (!nlp.orgs.isEmpty()) {
            String org = nlp.orgs.get(0).trim();
            if (org.length() >= 2 && org.length() <= 55) return org;
        }
        return "";
    }

    private static String extractJobTitle(String text, String company) {
        for (String line : text.split("\\r?\\n")) {
            if (line.equals(company)) continue;
            String low = line.toLowerCase(Locale.US);
            for (String kw : TITLE_KEYWORDS) {
                if (low.contains(kw)) {
                    if (line.length() <= 60) return line.trim();
                }
            }
        }
        return "";
    }

    private static String extractFullName(String text, NlpSignals nlp, CardRecord c) {
        if (!nlp.persons.isEmpty()) {
            String p = nlp.persons.get(0).trim();
            if (p.length() >= 2 && p.length() <= 48 && !p.equals(c.company)) return p;
        }
        for (String line : text.split("\\r?\\n")) {
            if (line.startsWith("คุณ") || line.startsWith("นาย") || line.startsWith("นาง")
                    || line.startsWith("ดร.") || line.toLowerCase(Locale.US).startsWith("mr.")
                    || line.toLowerCase(Locale.US).startsWith("ms.")) {
                if (line.length() <= 48) return line.trim();
            }
        }
        for (String line : text.split("\\r?\\n")) {
            String s = line.trim();
            if (s.isEmpty() || s.equals(c.company) || s.equals(c.jobTitle)) continue;
            if (!c.email.isEmpty() && s.contains(c.email)) continue;
            if (!c.website.isEmpty() && s.contains(c.website)) continue;
            if (!c.phone.isEmpty() && s.contains(c.phone)) continue;
            if (s.matches("^[0-9+\\-()\\s]+$")) continue;
            if (s.length() >= 2 && s.length() <= 44) return s;
        }
        return !c.company.isEmpty() ? c.company : "Contact";
    }

    private static String extractAddress(String text, CardRecord c) {
        List<String> addr = new ArrayList<>();
        for (String line : text.split("\\r?\\n")) {
            if (line.equals(c.fullName) || line.equals(c.company) || line.equals(c.jobTitle)) continue;
            String low = line.toLowerCase(Locale.US);
            if (line.contains("ถนน") || line.contains("เขต") || line.contains("แขวง")
                    || line.contains("จังหวัด") || line.contains("กรุงเทพ") || line.contains("ถ.")
                    || low.contains("road") || low.contains("rd.") || low.contains("bangkok")
                    || low.contains("thailand") || line.matches(".*\\b10\\d{3}\\b.*")) {
                addr.add(line.trim());
            }
        }
        return String.join(", ", addr);
    }
}
