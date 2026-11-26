# ROVELIA – Academic Demonstration & Presentation Outline

1. **Introduction & Problem Statement (2 min)**
   - Need for an offline-first, privacy-respecting, bilingual (English/Persian) task manager without cloud tracking.
2. **System Architecture & Engineering Design (3 min)**
   - Pure Java 11, XML ViewBinding, Material Design 3, MVVM + Use Cases + Room SQLite Repository architecture.
   - Off-main-thread execution via `AppExecutors`.
3. **Database Schema & Data Integrity (3 min)**
   - Normalized schema (`tasks`, `categories`, `tags`, `task_tag_cross_ref`, `reminders`).
   - Safe custom category deletion (`ON DELETE SET NULL` + transactional reassignment to `Other`) and preservation of existing version 1 databases.
4. **Bilingual Localization & Jalali Calendar Engine (3 min)**
   - Live demonstration of switching between English LTR and Persian RTL (`fa`), Persian digits (`۰-۹`), and Solar Hijri (Jalali) vs. Gregorian calendar navigation.
5. **Security & Cryptographic Backup Design (3 min)**
   - Parameterized Room queries, non-exported internal receivers, `allowBackup="false"`, and portable AES-256-GCM (PBKDF2-HMAC-SHA256) encrypted backup/restore.
6. **Testing (2 min)**
   - Walkthrough of the unit and Robolectric suites described in `TESTING_REPORT.md`.
