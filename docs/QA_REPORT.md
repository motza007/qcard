# QCard QA & Live Visual Report (`docs/QA_REPORT.md`)

**Package ID:** `com.pmdeveloper.qcard`  
**Version:** `1.1.1` (`versionCode 3`)  
**Date:** 2026-12-06  
**Verdict:** `PASS`

## 1. Live Real-Device Visual Fix & Inspection (`SM-G770F` Unlocked)
- **Live Screenshot:** `docs/qa_qcard_v111_live.png` (`127,476 bytes`, inspected visually on unlocked `SM-G770F`).
- **Fixes Applied & Verified on Hardware:**
  - Fixed `dockNavBtn()` `WRAP_CONTENT` + `Gravity.CENTER_HORIZONTAL` on both icons & labels (`กระเป๋านามบัตร`, `นามบัตรฉัน`) and widened center spacer to `spaceH(138)` so zero overlap occurs with `สแกนนามบัตร`.

## 2. Host Unit Tests & Packaging
- **HostCardParserTest:** `17/17` passed (`failed=0`).
- **Signed AAB (`build/outputs/bundle/release/qcard-release.aab`, `29.69 MB`):** `jarsigner -verify` -> `jar verified.`
- **Signed APK (`build/outputs/apk/release/qcard-release.apk`, `29.87 MB`):** `zipalign -c -P 16 4` -> `exit 0`, `versionCode='3' versionName='1.1.1'`, `targetSdkVersion:'36'`.
- **SM-G770F Runtime:** `LaunchState: COLD` (`TotalTime: 605`), `12-06 15:22:13.502 I QCardAI : nativeLoadText rc=0 nativeLoadNlp rc=0`, `0` crashes in `logcat -b crash`.
