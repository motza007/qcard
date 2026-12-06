# Privacy Policy — QCard: Executive Business Card Wallet & Offline CRM

**Last Updated:** December 6, 2026  
**Developer:** PM.Developer  
**Package ID:** `com.pmdeveloper.qcard`  
**Contact:** `https://github.com/motza007/qcard/issues`

## 1. 100% On-Device Processing & Zero Cloud Uploads
QCard processes business card images, optical character recognition (OCR), and natural language entity extraction **100% locally on your Android device**.  
- Card photos, extracted names, phone numbers, email addresses, LINE IDs, websites, and CRM notes are **never uploaded** to PM.Developer servers or third-party AI APIs.
- All scanned cards and your personal Digital Business Card ("My Card") are stored exclusively inside the app's private storage on your device.

## 2. Permissions & Storage Access
- **Camera & Photo Picker / SAF:** Used strictly when you tap **Scan Card** or pick a photo to extract contact details. QCard does not request broad media library permissions (`READ_MEDIA_IMAGES` / `READ_EXTERNAL_STORAGE`).
- **Save to Device Contacts (Intent-Based):** When you tap **Save Contact**, QCard opens your device's built-in Contacts app via Android's standard `InsertOrEdit` system screen so you explicitly confirm saving. QCard does **not** request `READ_CONTACTS` or `WRITE_CONTACTS`.
- **Call & Share:** Tapping **Call** opens your phone dialer (`ACTION_DIAL`) without making background calls or requesting `CALL_PHONE`.

## 3. Offline vCard QR & Exports
- Your digital business card QR code is generated offline on-device using standard vCard 3.0 formatting and does not phone home.
- Exporting CRM Excel (`.xlsx` / `.csv`) or contact cards (`.vcf`) happens locally and is shared only when you choose a destination via Android Share Sheet.

## 4. In-App Purchases & Advertising
- **Google Play Billing:** Optional lifetime Pro upgrade (`qcard_pro_lifetime`) is processed securely by Google Play. QCard does not collect or store credit card numbers.
- **No Ad Tracking When Offline:** Core business card scanning works completely offline. Any future consent prompts for AdMob follow Google UMP regulations.

## 5. Data Deletion
You control your data completely: you can edit or delete any saved card at any time inside QCard, clear wallet data in Android System Settings, or uninstall the app to remove all local card records permanently.
