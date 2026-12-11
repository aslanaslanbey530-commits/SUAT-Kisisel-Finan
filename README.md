# SUAT Finans 4.0 – SSA Premium Finance

Android Studio project for `com.suat.finans`.

## This source package
- Keeps the existing application ID, namespace, launcher resources, and `suat_finans` SharedPreferences namespace.
- Reads the legacy `entries` JSON (including the older `planned` field) and migrates it to AES-256-GCM encrypted local storage backed by Android Keystore when the app next saves entries. If Keystore encryption is unavailable, it retains the legacy local-storage fallback rather than discarding data.
- Retains the existing 7/15/30/60/90-day cash-flow forecast, transaction history, CSV export, JSON backup/restore, PIN gate, and the under-1,000-TL card-installment restriction.
- Adds a card-management screen with total limit, manually entered bank-available limit, calculated available limit, and discrepancy display. Card expenses are matched by the card name entered in the transaction's account/payment-channel field.
- Adds Android notification reminders for unpaid transactions due today or tomorrow. Android 13+ notification permission is requested in-app.

## Important limitations / verification
- Bank balances and card limits are **not** fetched automatically from banks. The bank-reported available limit is entered manually.
- The existing PIN remains a local PIN gate; biometric authentication has not been implemented in this source revision.
- The existing JSON export/restore remains a plain JSON backup; it is not password-encrypted.
- Loan/credit schedules, inter-account transfer workflows, TTS voice announcements, and advanced 3-level alert rules are not yet implemented.
- A local Gradle build was not run in the editing environment because Gradle is not installed. The GitHub Actions workflow is retained for building after manual upload.

## Build
Open the project in Android Studio, or run `gradle --no-daemon assembleDebug` in an environment with Gradle 8.9 and Java 17.
