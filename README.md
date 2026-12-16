# SUAT Finans 4.0 – SSA Premium

Android Studio project for SUAT Finans, using the existing application ID `com.suat.finans` and retaining the `suat_finans` SharedPreferences namespace and legacy transaction JSON format.

## Secure entry
- First launch asks the user to create and confirm a six-digit PIN.
- Subsequent launches show the dark SSA Premium PIN lock screen.
- Optional Android BiometricPrompt login (fingerprint / supported device biometrics) can be enabled in Settings. PIN remains the fallback.
- PINs are stored as salted SHA-256 hashes rather than plaintext. Existing legacy plaintext PIN values are migrated on first launch; their original length remains accepted so existing users are not locked out.

## Build
Open this folder in Android Studio and let Gradle sync. The project targets Android SDK 35 and Java 17. The build workflow in `.github/workflows/build-apk.yml` builds the debug APK on GitHub Actions.

## Compatibility note
The app continues to use the existing `suat_finans` preferences and `entries` JSON key to preserve existing transaction records. This archive has not been verified by an Android Gradle build in this environment; run the GitHub Actions workflow before installing it over an existing app. Do not uninstall the existing app as a troubleshooting step before backing up its data.


Dashboard UI refresh for SUAT Finans 4.1 is maintained on `feature/suat-finans-4-1`.

Dashboard visual refresh trigger: 2026-12-16T19:29:54.641Z

Dashboard usability refinement: 2026-12-16T19:30:40.578Z

Dashboard compile fix trigger: 2026-12-16T20:05:00Z


SUAT Finans 4.2.0: tahsilat/tediye durumları, piyasa verileri ve uygulama içi güncelleme bağlantısı.


Build trigger: SUAT Finans 4.2.0 composable compile fix.
