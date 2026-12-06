# QCard Release Checklist (`docs/RELEASE_CHECKLIST.md`)

- **App Name:** QCard: Offline Business Card Scanner & CRM
- **Package ID:** `com.pmdeveloper.qcard`
- **Version:** `1.1.1` (`versionCode 3`)
- **Play Console Account:** `PM.Developer` (`4674917186032183887`)
- **GitHub Repository:** `https://github.com/motza007/qcard`
- **Privacy Policy Gist:** `https://gist.github.com/motza007/d05c8346ebc250e6418e4e53c8b3a278`
- **Developer Website (`app-ads.txt`):** `https://motza007.github.io`

## Signed Release Artifacts & Integrity
- **AAB Path:** `build/outputs/bundle/release/qcard-release.aab` (`29.69 MB`) — verified via `jarsigner -verify` (`jar verified.`)
- **APK Path:** `build/outputs/apk/release/qcard-release.apk` (`29.87 MB`) — verified via `apksigner verify` & `zipalign -c -P 16 4` (`exit 0`, 16 KB page-aligned)
- **Upload Keystore SHA-256:** `a0bd72b0db3aa20fd4e9c43553bbe78bd110ebc97524ffb01724bd407b8f6c3e` (`A0:BD:72:B0:DB:3A:A2:0F:D4:E9:C4:35:53:BB:E7:8B:D1:10:EB:C9:75:24:FF:B0:17:24:BD:40:7B:8F:6C:3E`)
- **targetSdkVersion:** `36` (`arm64-v8a`, `useLegacyPackaging = false`, R8 `minifyEnabled true` + `shrinkResources true`)

## Play Billing & Permissions
- **One-Time Product SKU:** `qcard_pro_lifetime` (Play Billing `8.0.0`)
- **Declared Permissions:** `CAMERA`, `INTERNET`, `ACCESS_NETWORK_STATE`, `com.android.vending.BILLING`
- **No Restricted Permissions:** Zero `READ_MEDIA_IMAGES`, zero `READ_EXTERNAL_STORAGE`, zero `READ_CONTACTS` / `WRITE_CONTACTS`.

## Store Graphics (`playstore_assets/`)
- App Icon: `playstore_assets/icon_512.png`
- Feature Graphic (EN / TH): `playstore_assets/feature_graphic_1024x500_en.png`, `playstore_assets/feature_graphic_1024x500_th.png`
- Phone Screenshots EN (`en/`): `01-wallet.png`, `02-mycard-qr.png`, `03-crm-tags.png`, `04-menu-bilingual.png`
- Phone Screenshots TH (`th/`): `01-wallet.png`, `02-mycard-qr.png`, `03-crm-tags.png`, `04-menu-bilingual.png`

## CEO Upload Queue (Lane B Handover)
1. Create app `com.pmdeveloper.qcard` in Play Console (`PM.Developer`).
2. Complete Store Listings (`en-US` & `th` from `docs/STORE_LISTING.md`), upload screenshots/icon/feature graphic, and set Privacy Policy URL.
3. Upload `qcard-release.aab` to Internal/Production release, then activate One-Time Product SKU `qcard_pro_lifetime`.
