# MadiTrade Android — Build & Catatan Keamanan

## Langkah Build
1. Buka project di Android Studio (AGP 9.x / Gradle Kotlin DSL).
2. Build APK debug: `./gradlew :app:assembleDebug`
3. Jalankan unit test JVM: `./gradlew :app:testDebugUnitTest`
4. Release build: siapkan keystore melalui variabel lingkungan `KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`, lalu jalankan `./gradlew :app:assembleRelease`.

## Catatan Arsitektur & Keamanan
- Chart candlestick digambar murni dengan Jetpack Compose `Canvas` (tanpa WebView / library chart pihak ketiga).
- Kunci API (Twelve Data, Finnhub, FRED, token MetaAPI/Bridge) dienkripsi menggunakan **Android Keystore AES-256-GCM** (`KeyVault.kt`) dan tidak pernah ditulis ke log atau parameter URL Twelve Data/MetaAPI.
- `cleartextTrafficPermitted="false"` diterapkan di `res/xml/network_security_config.xml`.
- `allowBackup="false"` diterapkan di `AndroidManifest.xml`.
- Tidak ada analitik, iklan, atau pelacak pihak ketiga.
- Tidak ada eksekusi order otomatis dari sinyal MadiTrade; MT5 hanya bersifat pemantauan posisi/histori atas kredensial user.

## Yang Belum Bisa Diuji Otomatis dari Container
- Streaming WebSocket live Binance pada jaringan perangkat fisik.
- Kuota & rotasi HTTP 429 Twelve Data / Finnhub / FRED menggunakan kunci produksi milik user.
- Koneksi langsung MetaAPI.cloud dan self-hosted Bridge VPS MT5.
- Performa frame-rate 60fps Canvas chart pada HP fisik flagship/budget.
- Notifikasi Foreground Service `dataSync` pada Android 14+.
