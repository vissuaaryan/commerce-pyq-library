# Commerce PYQ Library (Class 12 Bihar Board • 2015–2025)

Offline-first Android app for **Class 12 Commerce (BSEB — Bihar Board)** Previous Year Question Papers (2015–2025), Model Papers, and Guess Papers.

## Pre-Bundled Question Papers (68 PDFs, 2015–2025)

All 68 verified Bihar Board Class 12 Commerce PYQs are pre-bundled directly inside `app/src/main/assets/preloaded_pdfs/` and seeded automatically into the offline Room database on first launch:

- **Accountancy (Code 220):** 11 papers (2015–2025)
- **Business Studies (Code 217):** 11 papers (2015–2025)
- **Economics (Code 219):** 11 papers (2015–2025)
- **Entrepreneurship (Code 218):** 11 papers (2015–2025)
- **English (Code 105/205):** 13 papers (2015–2025, including 2018 50-marks & 100-marks sets)
- **Hindi (Code 106/206):** 11 papers (2015–2025)

Papers are organized cleanly by **Category → Subject → Year** with **no Hindi/English medium division**.

## Features

- **100% Offline Access:** All 68 PYQ PDFs open, search, share, and export to Downloads offline without any login or internet.
- **Built-in PDF Reader:** Pinch-to-zoom, page slider, full-screen mode, resume last read page, in-PDF text search, download, and share.
- **Smart Search:** Instant filtering by Subject, Year, and Paper Type (e.g., `Accountancy 2025`, `Economics 2023`, `Hindi 2024`, `English 2018`).
- **Admin Upload Panel (Default PIN: `2468`):** Batch-upload new Model Papers, Guess Papers, or future 2026+ PYQs with automatic PDF text + offline OCR analysis and SHA-256 duplicate detection.

## Build APK via GitHub Actions

1. Extract this ZIP and push the `commerce-pyq-library` folder to a GitHub repository.
2. Open the **Actions** tab → **Build Commerce PYQ Library Debug APK**.
3. Download the `CommercePyqLibrary-debug-apk` artifact and install `app-debug.apk` on your Android phone.
