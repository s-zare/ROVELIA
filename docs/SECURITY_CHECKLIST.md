# ROVELIA – Security & Privacy Checklist

This is a code-level checklist, not an independent security audit. Unencrypted JSON backups are supported; use a strong passphrase and protect exported files.

- [x] **Internal Storage Isolation**: SQLite database and `MODE_PRIVATE` preferences are stored exclusively in private internal app storage.
- [x] **Automatic Cloud Backup Disabled**: `android:allowBackup="false"` and explicit exclusions in `backup_rules.xml` and `data_extraction_rules.xml` prevent silent background cloud uploads; manual user-controlled export/import is provided via Android Storage Access Framework (SAF).
- [x] **Room SQL Queries**: DAO queries use Room, with bound parameters (`:param`) where values are supplied.
- [x] **Authenticated Backup Encryption**: `KeystoreCryptoManager` uses `AES/GCM/NoPadding` (256-bit key, 128-bit tag, fresh 12-byte SecureRandom IV) with `PBKDF2WithHmacSHA256` (600,000 iterations for new files, fresh 16-byte salt; older files are read with the count stored in them) for portable encrypted backups and `AndroidKeyStore` for device-local encryption.
- [x] **Permissions**: The source manifest declares `POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED`, and `SCHEDULE_EXACT_ALARM`. The version 1.0 debug APK merged manifest also included AndroidX-provided `WAKE_LOCK`, `ACCESS_NETWORK_STATE`, `FOREGROUND_SERVICE`, and an app-specific dynamic receiver permission. That APK did not declare Internet, storage, camera, microphone, location, or contacts permissions.
- [x] **Component Export Hardening**:
  - `ReminderBroadcastReceiver`: `android:exported="false"`
  - `NotificationActionReceiver`: `android:exported="false"`
  - `BootAndTimeChangeReceiver`: `android:exported="true"` with an action allowlist (`BootAndTimeChangeReceiver.isAllowedSystemAction`).
- [x] **Immutable PendingIntents**: All `PendingIntent` instances specify `PendingIntent.FLAG_IMMUTABLE` and explicit component classes.
- [x] **Input Validation & Atomic Restore**: `InputSanitizer` and `BackupExportImportManager` enforce a 5 MB file limit, strip control characters, validate all fields before opening a database transaction, and execute imports inside `db.runInTransaction(...)`.
- [x] **Passphrase Dialog**: the backup dialog sets `FLAG_SECURE` so the passphrase is not captured in screenshots or the recents thumbnail.
- [x] **Release Build**: R8 minification and resource shrinking are enabled for release.
- [x] **Redacted Logging**: `SafeLogger` suppresses debug logs in release builds and never logs task content or passphrases.

## Aurora release checks aligned with OWASP MASVS

| Area | Implementation | Release check |
|---|---|---|
| MASVS-STORAGE / MASVS-CRYPTO | Encrypted export is the initial dialog choice. A readable JSON export requires an explicit selection. The 12-character minimum applies to new encrypted files. | Check new encrypted export and restore, restore a legacy file, then reject an incorrect passphrase without modifying tasks. |
| MASVS-PLATFORM / MASVS-PRIVACY | New reminders use a generic title by default. A separate public notification omits task data. | Check the default and opt-in modes on a locked and unlocked phone using its notification settings. |
| MASVS-CODE | The planner uses the existing database schema and backup format. | Upgrade over a populated, identically signed installation. Check selected-day dates, repeated entries and alarm times after a restart. |

Reference: [OWASP Mobile Application Security Verification Standard](https://mas.owasp.org/MASVS/).
