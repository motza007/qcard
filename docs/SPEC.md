# QCard — Technical & Product Specification (`docs/SPEC.md`)

- **App Name:** QCard: Offline Business Card Scanner & CRM
- **Package ID:** `com.pmdeveloper.qcard`
- **Version:** `1.1.0` (`versionCode 2`)
- **Stack:** `android-qtensor` (Java 17, AGP 8.7.2, Gradle 8.9, `compileSdk 36`, `targetSdk 36`, `minSdk 26`, `arm64-v8a`)
- **AI Engine:** `libqtensor_ocr_jni.so` (`package com.qtensor.ocr;`) + `openthai22_text.qocr` + `openthai20_nlp_lite.qnlp` (`100%` offline, zero VLM, `KAIZEN-004`/`007`)

## Core Architecture
1. **QTensor Card Pipeline (`QCardModelManager`, `BusinessCardParser`):**
   - Runs OpenThai 2.2 Text OCR + OpenThai 2.0 NLP Lite on camera/gallery business card photos.
   - Extracts `fullName`, `jobTitle`, `company`, `phone`, `email`, `lineId`, `website`, `address`, and auto-tags (`VIP`, `Client`, `Partner`, `Supplier`, `Lead`).
   - Strictly enforces `KAIZEN-016`: strips JSON envelopes, `<!-- BBOX -->`, Markdown markers, and raw `NLP:` prefixes from `detailText` and persisted storage.
2. **Offline CRM Wallet (`CardWalletStore`):**
   - Stores card records and persistent private card photos under `filesDir/cards/`.
   - Live search across name, company, title, phone, and LINE ID, plus tag/VIP quick filtering.
   - Exports multi-card CRM spreadsheets (`OcrExcelExporter` `.xlsx` / `.csv`) and vCard 3.0 (`.vcf`) via `CardShareProvider`.
3. **My Digital Card, Profile Photo & QR (`VCardQrHelper`):**
   - Clickable rounded-square avatar/logo on **My Card** (selected via Android Photo Picker / SAF — zero `READ_MEDIA_IMAGES`), rendered with Champagne Gold outline or 2-character monogram fallback.
   - Offline scannable QR code generation (`com.google.zxing:core:3.5.3`) from text-only RFC vCard 3.0 payload (`VERSION:3.0`) so camera scanning remains fast and reliable.
   - 1-tap **Share Card Image** (`1200x680` Obsidian-Gold PNG card including avatar/logo + contact info + live QR) and **Share `.vcf`** with embedded `160x160` JPEG `PHOTO;ENCODING=b;TYPE=JPEG`.
4. **Monetization & Policy (`DailyQuotaManager`, `ProEntitlementManager`):**
   - Free tier: `5` card scans/day with offline daily quota reset.
   - Lifetime Pro unlock: Play Billing `8.0.0` one-time product SKU `qcard_pro_lifetime` + Restore Purchase + encrypted offline Pro entitlement flag.
   - Zero broad permissions: uses Camera/Photo Picker/SAF, `ACTION_DIAL`, and `ContactsContract.Intents.Insert.ACTION`.
