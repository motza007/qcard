package com.pmdeveloper.qcard;

/**
 * Structured business card contact stored in QCard's private offline CRM wallet.
 */
public class CardRecord {
    public String id;
    public String fullName;
    public String jobTitle;
    public String company;
    public String phone;
    public String email;
    public String lineId;
    public String website;
    public String address;
    public String tagKey;      // VIP, Client, Partner, Supplier, Lead
    public String note;
    public String detailText;  // Clean plain-text OCR summary (KAIZEN-016)
    public String imagePath;   // Persistent JPEG under filesDir/cards/
    public long createdAtMs;
}
