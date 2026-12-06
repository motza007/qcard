# QCard QA & Verification Report (`docs/QA_REPORT.md`)

**Package ID:** `com.pmdeveloper.qcard`  
**Version:** `1.1.0` (`versionCode 2`)  
**Date:** 2026-12-06

## 1. Host Unit Tests (`HostCardParserTest`)
- **Result:** `17/17` passed (`failed=0`)
- Verified Thai+English extraction: `TH_NAME`, `TH_COMPANY`, `TH_TITLE`, `TH_PHONE` (`+66`), `TH_EMAIL`, `TH_LINE`, `TH_WEB`, `TH_TAG_VIP` (`VIP` auto-tag on CEO/กรรมการผู้จัดการ), `EN_NAME`, `EN_COMPANY`, `EN_TITLE`, `EN_PHONE`, `EN_EMAIL`, `EN_LINE`, `EN_WEB`.
- Verified `KAIZEN-016` clean output sanitization (`TH_DETAIL_CLEAN`, `SANITIZE_DETAIL`): zero `{`, `<!--`, `BBOX`, `**`, or `NLP:` leaked into end-user detail text.

## 2. KAIZEN-017 Product-Value Upgrade Verified (`v1.1.0`)
- **My Card Profile Photo / Company Logo:** Clickable rounded-square avatar container (`68x68dp`, `#F59E0B` stroke) via Android Photo Picker / SAF (`zero READ_MEDIA_IMAGES`), with `Change Photo` / `Remove Photo` actions in `Edit My Card` and crisp 2-char monogram fallback.
- **vCard 3.0 `.vcf` Embedded Photo (`toVCardWithPhoto`):** Shares `.vcf` files with embedded `160x160` JPEG `PHOTO;ENCODING=b;TYPE=JPEG` while keeping `toVCard` QR payloads text-only for instant camera recognition.
- **1-Tap Share Card Image (`.png`):** Generates `1200x680` Obsidian Titanium + Champagne Gold PNG card (avatar/monogram + contact details + ZXing QR) served via `CardShareProvider` (`image/png`).

## 3. Release Packaging & 16 KB ELF Alignment
- **Gradle Build:** `gradle bundleRelease assembleRelease --no-daemon` -> `BUILD SUCCESSFUL in 28s` (`55 actionable tasks: 23 executed, 32 up-to-date`).
- **Signed AAB (`build/outputs/bundle/release/qcard-release.aab`, `29.69 MB`):** `jarsigner -verify` -> `jar verified.`
- **Signed APK (`build/outputs/apk/release/qcard-release.apk`, `29.87 MB`):** `apksigner verify` -> `Signer #1 certificate SHA-256 digest: a0bd72b0db3aa20fd4e9c43553bbe78bd110ebc97524ffb01724bd407b8f6c3e`.
- **16 KB Alignment:** `zipalign -c -P 16 4` -> `exit 0`.
- **Manifest Badging (`aapt2 dump badging`):** `package: name='com.pmdeveloper.qcard' versionCode='2' versionName='1.1.0'`, `targetSdkVersion:'36'`, `native-code: 'arm64-v8a'`, minimal permissions (`CAMERA`, `INTERNET`, `ACCESS_NETWORK_STATE`, `com.android.vending.BILLING`).

## 4. Real-Device Smoke & Native AI Verification (`SM-G770F` / `RF8N30L7JBE`)
- **ADB Install:** `Performing Streamed Install -> Success`
- **Activity Cold Launch:** `am start -W -n com.pmdeveloper.qcard/.MainActivity` -> `Status: ok` (`LaunchState: COLD`, `TotalTime: 661`, `WaitTime: 667`)
- **Native Engine Logcat:** `12-06 14:36:38.134 19179 19237 I QCardAI : nativeLoadText rc=0 nativeLoadNlp rc=0`
- **Crash Buffer (`logcat -d -b crash`):** `0` crashes recorded.
