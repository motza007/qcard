# QCard QA & Verification Report (`docs/QA_REPORT.md`)

**Package ID:** `com.pmdeveloper.qcard`  
**Version:** `1.0.0` (`versionCode 1`)  
**Date:** 2026-12-06

## 1. Host Unit Tests (`HostCardParserTest`)
- **Result:** `17/17` passed (`failed=0`)
- Verified Thai+English extraction: `TH_NAME`, `TH_COMPANY`, `TH_TITLE`, `TH_PHONE` (`+66`), `TH_EMAIL`, `TH_LINE`, `TH_WEB`, `TH_TAG_VIP` (`VIP` auto-tag on CEO/กรรมการผู้จัดการ), `EN_NAME`, `EN_COMPANY`, `EN_TITLE`, `EN_PHONE`, `EN_EMAIL`, `EN_LINE`, `EN_WEB`.
- Verified `KAIZEN-016` clean output sanitization (`TH_DETAIL_CLEAN`, `SANITIZE_DETAIL`): zero `{`, `<!--`, `BBOX`, `**`, or `NLP:` leaked into end-user detail text.

## 2. Release Packaging & 16 KB ELF Alignment
- **Gradle Build:** `gradle bundleRelease assembleRelease --no-daemon` -> `BUILD SUCCESSFUL in 36s` (`55 actionable tasks`).
- **Signed AAB (`build/outputs/bundle/release/qcard-release.aab`, `29.68 MB`):** `jarsigner -verify` -> `jar verified.`
- **Signed APK (`build/outputs/apk/release/qcard-release.apk`, `29.87 MB`):** `apksigner verify` -> `Signer #1 certificate SHA-256 digest: a0bd72b0db3aa20fd4e9c43553bbe78bd110ebc97524ffb01724bd407b8f6c3e`.
- **16 KB Alignment:** `zipalign -c -P 16 4` -> `exit 0`.
- **Manifest Badging (`aapt2 dump badging`):** `targetSdkVersion:'36'`, `native-code: 'arm64-v8a'`, minimal permissions (`CAMERA`, `INTERNET`, `ACCESS_NETWORK_STATE`, `com.android.vending.BILLING`).

## 3. Real-Device Smoke & Native AI Verification (`SM-G770F` / `RF8N30L7JBE`)
- **ADB Install:** `Performing Streamed Install -> Success`
- **Activity Launch:** `am start -W -n com.pmdeveloper.qcard/.MainActivity` -> `Status: ok` (`WaitTime: 3108`)
- **Native Engine Logcat:** `12-06 13:32:31.818  6563  6619 I QCardAI : nativeLoadText rc=0 nativeLoadNlp rc=0`
- **Crash Buffer (`logcat -d -b crash`):** `0` crashes recorded.
- **Display State Note:** During automated capture, the attached `SM-G770F` screen was behind keyguard lock (`isKeyguardShowing=true`, `mCurrentFocus=NotificationShade`), so live visual inspection focused on all generated `1080x1920` studio assets (`en/` + `th/`) where zero glyph issues (`□□`) or text clipping were confirmed after typography/pill-width fixes. Unlocking `SM-G770F` will allow manual interactive camera-scan spot-checking on hardware.
