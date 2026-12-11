# SUAT Finans 4.0 – SSA Premium Finance

Android Studio kaynak projesi. Uygulama kimliği `com.suat.finans` olarak korunmuştur.

## 4.0 arayüz güncellemesi
- Koyu lacivert / gece teması ve turkuaz-viyole geçişli premium kart yüzeyleri.
- Alt gezinme: Özet, İşlemler, Raporlar, Kartlar, Ayarlar.
- Kartlar ekranında kayıtlı işlem hesaplarından türetilen banka/kart görünümü ve gerçekleşen giriş/çıkış özeti.
- Mevcut gelir-gider, vade, 7/15/30/60/90 günlük nakit görünümü, CSV ve JSON yedek işlevleri korunmuştur.
- 1.000 TL altındaki kart işlemlerinde taksit engeli korunmuştur.

## Veri uyumluluğu
Mevcut `suat_finans` SharedPreferences alanı ve `entries` JSON kayıt biçimi korunur. Uygulama verisini silmeyin. Yeni sürümün mevcut APK üzerine kurulabilmesi imza anahtarının aynı olmasına bağlıdır; bu proje tek başına mevcut imza anahtarını içermez.

## Henüz tamamlanmamış kapsam
Bu sürüm, görsel tema ve gezinme düzenlemesini içerir. Gerçek banka API bağlantısı, kullanıcı tanımlı kart limitleri ve banka limiti mutabakatı, AES ile şifreli depolama/yedek, biyometrik doğrulama, TTS sesli uyarılar ve gelişmiş kredi modülü tamamlanmış özellikler değildir. Kartlar ekranı mevcut işlem kayıtlarından hesap görünümü üretir; bağımsız kart tanımlama veritabanı değildir.

## Derleme
Android Studio ile açıp Gradle Sync ve `assembleDebug` çalıştırın. Bu teslim ortamında Android SDK/Gradle derlemesi çalıştırılamadığı için derleme sonucu doğrulanmamıştır. GitHub Actions iş akışı `.github/workflows/build-apk.yml` dosyasındadır.
