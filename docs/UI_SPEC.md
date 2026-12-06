# QCard — Visual & UI Design Specification (`docs/UI_SPEC.md`)

- **Theme Concept (Anti-Slop Editorial Architecture — KAIZEN-008/009):**
  - **Light Surface (Editorial Linen):** `#FAF8F5` canvas, `#FFFFFF` physical card surface, `#E7E2DA` card border, `#181615` Obsidian ink, `#C27803` Champagne Bronze primary accent.
  - **Dark Surface (Obsidian Titanium):** `#0C0B0A` canvas, `#171513` card surface, `#2A2622` border, `#FAF8F5` Ivory ink, `#F59E0B` Burnished Gold accent.
- **Layout Rhythm (Zero Generic 3-Tab Header):**
  1. Compact top bar (`QCard`, daily quota caption, 3-line Hamburger Menu `ic_menu` containing Theme toggle, `EN / TH` instant language switch, QCard Pro upgrade, Restore Purchase).
  2. Live search pill (`Search name, company, phone, LINE...`) retaining focus smoothly while filtering.
  3. **Asymmetric Bento Row:** Obsidian Hero card (total cards + 1-tap `Excel` / `.vcf` actions) paired with Warm Sand `VIP & Leads` filter tile.
  4. **Tactile Physical Card Stack:** Crisp rounded business-card rows featuring color-coded CRM spine bar, 2-letter monogram badge, tag pill, and direct 1-tap `Call` + `Save Contact` action pills.
  5. **Floating Bottom Navigation Dock + Raised Center Scan FAB:** `Wallet` | `[ + Scan Card ]` | `My Card` (no crowded top tabs).
- **Icons & Accessibility:**
  - Strictly 24dp monochrome `VectorDrawable` icons (`ic_phone`, `ic_mail`, `ic_qr`, `ic_user_plus`, `ic_wallet`, `ic_search`, `ic_plus`, `ic_menu`), **zero emojis** on buttons or cards.
  - Minimum 48dp touch targets, edge-to-edge safe insets (`targetSdk 36`), Thai tone/vowel line-height clearance, and zoomable card photo preview modal (`KAIZEN-008`).
