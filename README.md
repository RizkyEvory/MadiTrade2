<div align="center">

# ⚡ MadiTrade

**Terminal Trading & Analisis Kuantitatif Deterministik untuk Android**

Dibangun & dikembangkan oleh **M4DI~UciH4** · [`github.com/RizkyEvory`](https://github.com/RizkyEvory)

[![Platform](https://img.shields.io/badge/Platform-Android-06070A?style=for-the-badge&logo=android&logoColor=FFB000)](https://developer.android.com/)
[![Language](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-06070A?style=for-the-badge&logo=kotlin&logoColor=FFB000)](https://kotlinlang.org/)
[![Package](https://img.shields.io/badge/Package-com.madi.tradepro1-FFB000?style=for-the-badge&labelColor=06070A)](https://github.com/RizkyEvory)
[![UI](https://img.shields.io/badge/Chart-Pure%20Compose%20Canvas-06070A?style=for-the-badge&logoColor=FFB000)](https://developer.android.com/compose)
[![Security](https://img.shields.io/badge/Vault-AES--256--GCM%20Keystore-2EBD85?style=for-the-badge&labelColor=06070A)](https://developer.android.com/privacy-and-security/keystore)

*Tanpa WebView · Tanpa library chart pihak ketiga · Tanpa iklan/analitik · Non-ML & deterministik*

</div>

---

## 📌 Tentang Proyek

**MadiTrade** adalah aplikasi terminal analisis pasar berbasis Android dengan estetika **Terminal Amber Premium** (`#06070A` / `#FFB000`). Seluruh grafik candlestick dirender langsung menggunakan **Jetpack Compose `Canvas`**, dipadukan dengan 7 mesin strategi kuantitatif deterministik, kalender ekonomi, berita gabungan, data makro AS (FRED), pemindai multi-simbol, backtester SL-first, jurnal trading CSV, dan panel pemantauan MT5.

> **⚠️ Pemberitahuan Risiko & Transparansi**
> - MadiTrade adalah alat analisis teknis berbasis aturan — **BUKAN nasihat keuangan** atau layanan pengelola dana.
> - Skor sinyal merupakan **checklist aturan teknis (0–100)**, **BUKAN probabilitas keuntungan**.
> - **Tidak ada eksekusi order otomatis** dari sinyal MadiTrade ke MT5. Semua keputusan trading sepenuhnya menjadi tanggung jawab pengguna.
> - Selalu uji strategi pada **Mode DEMO** terlebih dahulu sebelum mempertimbangkan risiko nyata.

---

## ✨ Fitur Utama

### 🎨 Desain & Layout Adaptif
- **Palet Terminal Amber Premium** (Dark mode only) dengan panel glassmorphism dan angka tabular (`JetBrains Mono` + `Inter` ter-bundle lokal di `res/font/`).
- **Mode Ramah Buta Warna** — tombol toggle untuk menukar warna naik/turun ke **Biru (`#4DA3FF`) / Oranye (`#FF9500`)**.
- **Layout Adaptif**:
  - **HP (`< 840dp`)**: Navigasi bawah 5 tab (`Pasar`, `Chart`, `Sinyal`, `Berita`, `Kalender`) + FAB Scanner.
  - **Tablet (`≥ 840dp`)**: Terminal 3 kolom — *Watchlist* `280dp` | *Chart* fleksibel | Panel kanan `360dp` (`Sinyal` / `Berita` / `Kalender`) + pita berita berjalan di bawah.
- **Mode DEMO Terkendali**: Spanduk indikator `DEMO` menempel di atas dan hanya dapat dimatikan dari Pengaturan melalui konfirmasi 2 langkah.

### 📈 Engine Chart Compose Canvas Murni
- Rendering candlestick (wick + body) dan histogram volume opsional tanpa WebView.
- Gestur penuh: **drag scroll**, **pinch zoom**, **double-tap reset** ke candle terbaru, dan **long-press crosshair** lengkap dengan HUD OHLC & *countdown* penutupan candle.
- Overlay **SMC** yang dapat dinyalakan/matikan per layer:
  - **Struktur** (swing `HH/HL/LH/LL` + label `BOS` / `CHoCH`)
  - **Order Block (OB)** unmitigated
  - **Fair Value Gap (FVG)**
  - **Likuiditas** (`EQH`, `EQL`, `PDH`, `PDL`)
  - **Premium / Discount** (garis ekuilibrium 50%)
  - **OTE Zone** (`0.618 – 0.786`)
  - **Sesi Pasar** (London & New York)
- Kotak **Entry / SL / TP** dengan badge **R:R** dan pill harga terakhir berwarna amber.

### 🧠 7 Mesin Strategi Deterministik (Non-ML, Tanpa Repaint)
Setiap strategi hanya mengevaluasi candle `closed = true`, dilengkapi **Edge Definition**, **Entry Qualification**, **Entry Rejection**, **Cooldown Bars**, dan **Reset Logic** berbasis kondisi (bukan waktu).

| # | Strategi | Konsep Utama |
| :-: | :--- | :--- |
| 1 | **SMC (Smart Money Concept)** | Sweep likuiditas + `CHoCH`/`BOS` + retest OB/FVG di zona Premium/Discount |
| 2 | **Wyckoff Phase** | Deteksi *Spring* (akumulasi) & *Upthrust* (distribusi) + konfirmasi volume |
| 3 | **Supply & Demand Zones** | Base + candle impulsif (>1.6 ATR), grade *Fresh / Retest-1 / Retest-2*, rejection di CE |
| 4 | **Volume Profile** | 20 bin / 50 candle (`POC`, `VAH`, `VAL`, `HVN`, `LVN`) — reversion & breakout |
| 5 | **Momentum Divergence** | Divergensi RSI(14) + histogram MACD di area Premium/Discount |
| 6 | **Volatility Breakout (VCP)** | Kontraksi lebar Bollinger Bands + penurunan ATR + breakout volume > 150% |
| 7 | **Fibonacci Confluence** | Retracement `50%–78.6%` + konfluensi EMA50/OB/FVG searah bias HTF |

**Filter Global Otomatis:**
- Blackout berita **High-impact** (`EUR/USD → EUR+USD`, `XAU/USD → USD`, Kripto → `USD`).
- Filter volatilitas ekstrem (ATR di bawah persentil `10` atau di atas persentil `95`).
- Batas **R:R minimum**, batas sinyal per hari per simbol, dan penolakan data basi (`> 2 interval`).
- Kartu sinyal berbahasa Indonesia lengkap dengan tombol **Lihat di chart** dan **Copy JSON** level.

### 🛠️ Alat Analisis Tambahan
- **Pemindai Multi-Simbol (Scanner)**: Memindai simbol watchlist sesuai prioritas kuota API.
- **Backtester Walk-Forward (SL-First)**: Evaluasi historis konservatif dengan kurva ekuitas Canvas + **Kalkulator Ukuran Posisi**.
- **Jurnal Trading Manual**: Simpan setup/catatan trading di Room dan **Ekspor CSV**.
- **Fundamental & Makro AS**: Indeks **Fear & Greed**, **BTC Funding Rate**, serta 8 seri makro **FRED** (`FEDFUNDS`, `CPIAUCSL`, `UNRATE`, `DGS10`, `DGS2`, `T10Y2Y`, `VIXCLS`, `DTWEXBGS`).
- **Panel MT5 (MetaAPI / Bridge Sendiri)**: Pemantauan posisi terbuka & 10 histori trade terakhir (read-only dari sisi sinyal MadiTrade).
- **Sinkronisasi Latar**: `WorkManager` periodik (15–30 menit) & opsional `Foreground Service` (`dataSync`).

---

## 🔑 Cara Mendapatkan API Key

MadiTrade menyimpan **seluruh API key secara lokal di perangkat Anda** menggunakan enkripsi **Android Keystore AES-256-GCM** (`KeyVault.kt`). Kunci tampil tersamar di UI, tidak pernah ditulis ke log, dan dikirim lewat header HTTP yang aman.

### Ringkasan Penyedia Data

| Layanan | Kegunaan | Perlu API Key? | Kuota Gratis (Umum) |
| :--- | :--- | :-: | :--- |
| **Binance Public API & WS** | Kripto (`BTCUSDT`, `ETHUSDT`, `SOLUSDT`, dll.) + Funding Rate | ❌ **Tidak Perlu** | Gratis (REST + WebSocket + fallback `binance.vision`) |
| **Forex Factory Feed** | Kalender ekonomi mingguan (cache 30 mnt, tanpa aktual palsu) | ❌ **Tidak Perlu** | Feed publik |
| **Fed RSS / RSS Kustom** | Rilis pers bank sentral (HTTPS) | ❌ **Tidak Perlu** | Gratis |
| **GDELT DOC 2.0** | Headline berita makro global | ❌ **Tidak Perlu** | ~1 req / 5 dtk |
| **Alternative.me F&G** | Indeks Crypto Fear & Greed | ❌ **Tidak Perlu** | Gratis (harian) |
| **Twelve Data** | Forex (`EUR/USD`), Emas (`XAU/USD`), Perak, ETF (`SPY/QQQ/DIA`) | ✅ **Ya** | Basic: 8 req/mnt, 800 req/hari |
| **Finnhub** | Berita pasar forex & kripto real-time | ✅ **Ya** | Free: 60 req/mnt |
| **FRED (St. Louis Fed)** | 8 indikator makro ekonomi AS | ✅ **Ya** | Gratis |
| **MetaAPI.cloud** *(opsional)* | Koneksi akun MetaTrader 5 (posisi & histori) | ✅ **Ya** | Tersedia *free tier* |

---

### Panduan Langkah demi Langkah

#### 1. Twelve Data (Forex, Logam Mulia & ETF Proksi)
1. Buka situs resmi: [https://twelvedata.com/](https://twelvedata.com/)
2. Klik **Sign Up** dan buat akun gratis (paket **Basic**).
3. Verifikasi alamat email Anda.
4. Masuk ke **Dashboard** → menu **API Keys** → salin *API Key* Anda.
5. Di aplikasi MadiTrade: buka ikon **Pengaturan (⚙)** → **Kunci API & Kuota** → pilih **TWELVEDATA** → beri label → tempel kunci → tekan **Simpan Terenkripsi**.

> **Catatan:** Indeks CFD seperti `NAS100` / `US30` / `SPX500` dipetakan ke proksi ETF resmi **`QQQ`**, **`DIA`**, dan **`SPY`**.

#### 2. Finnhub (Berita Forex & Kripto)
1. Buka situs resmi: [https://finnhub.io/](https://finnhub.io/)
2. Klik **Get free API key** dan daftar menggunakan email.
3. Setelah login, salin **API Key** langsung dari halaman **Dashboard**.
4. Di MadiTrade: **Pengaturan (⚙)** → **Kunci API & Kuota** → pilih **FINNHUB** → simpan terenkripsi.

#### 3. FRED — Federal Reserve Economic Data (Makro AS)
1. Buka situs resmi: [https://fred.stlouisfed.org/](https://fred.stlouisfed.org/)
2. Buat akun gratis di [https://fredaccount.stlouisfed.org/](https://fredaccount.stlouisfed.org/).
3. Masuk ke menu **My Account** → pilih **API Keys**.
4. Klik **Request API Key**, isi deskripsi singkat (misalnya: *"Personal macro dashboard"*), lalu setujui syarat penggunaan.
5. Salin API Key yang muncul.
6. Di MadiTrade: **Pengaturan (⚙)** → **Kunci API & Kuota** → pilih **FRED** → simpan terenkripsi.

#### 4. MetaAPI.cloud (Opsional — Panel MT5)
1. Buka [https://metaapi.cloud/](https://metaapi.cloud/) dan buat akun.
2. Tambahkan akun MT5 Anda (disarankan akun **demo** atau **investor/read-only password**).
3. Salin **Account ID** dari daftar akun yang sudah berstatus *Deployed*.
4. Buka menu **API Access** → buat **API Token** → salin token tersebut.
5. Di MadiTrade: ketuk chip **MT5** di kanan atas → pilih **MetaAPI (Rekomendasi)** → masukkan **Account ID** & **Token** → ketuk **Uji Koneksi**.

*Alternatif Self-Host:* Anda juga dapat memilih mode **Bridge Sendiri** dengan URL **HTTPS** yang menyediakan endpoint `/health`, `/positions`, dan `/history?limit=10`.

> **Peringatan Multi-Key:** Fitur rotasi multi-key di MadiTrade berstatus **mati secara bawaan**. Gunakan hanya kunci milik Anda sendiri dan patuhi ketentuan layanan masing-masing penyedia API.

---

## 🏗️ Arsitektur & Teknologi

```text
app/src/main/java/com/maditrade/app/
├── MadiApp.kt                  # Inisialisasi DI container, NotificationChannel & WorkManager
├── di/AppModule.kt             # Manual Dependency Injection (tanpa Hilt)
├── domain/model/               # Candle, FeedStatus, Timeframe, SymbolMapper, MT5 & FRED models
├── data/
│   ├── db/                     # Room Database (11 tabel + DAO + retensi candle)
│   ├── keys/                   # KeyVault (Android Keystore AES-256-GCM) & PreferencesStore (DataStore)
│   ├── net/                    # OkHttpClientFactory, TokenBucket & RateLimiter (backoff & 429)
│   ├── provider/               # Binance (REST+WS), TwelveData, Finnhub, ForexFactory, RSS, GDELT, FRED, F&G, MT5
│   └── repo/                   # MarketRepository (single source of truth)
├── engine/
│   ├── smc/                    # SwingDetector, BOS/CHoCH, OrderBlock, FVG, Liquidity, P/D, OTE
│   ├── strategy/               # Indicators + 7 Strategi Deterministik + StrategyEngine
│   └── backtest/               # Walk-forward Backtester (SL-first) & PositionCalculator
├── ui/
│   ├── theme/                  # Color.kt, Type.kt (Inter & JetBrains Mono), Theme.kt
│   ├── components/             # GlassPanel, GradeBadge, StatusPill, SignalCard, Shimmer, EmptyState
│   ├── chart/                  # Pure Compose Canvas Candlestick Chart Engine + SMC Overlays
│   ├── screens/                # Market, Chart, Signals, News, Calendar, Scanner, Fundamental, Backtest, Journal, ApiKeys, MT5, Settings, About
│   ├── MadiViewModel.kt        # StateFlow MVVM Controller
│   └── MadiTradeApp.kt         # Shell adaptif Compact (HP) & Expanded (Tablet 3-kolom)
├── service/                    # MonitorService (Foreground Service dataSync) & NotificationChannels
└── work/                       # RefreshWorker, CalendarWorker, NewsWorker
```

### Skema Database Room (11 Tabel)
`candles` · `signals` · `watchlist` · `news` · `calendar` · `api_keys` · `tokens` · `settings` · `jobs` · `mt5_accounts` · `journal`

---

## 🔒 Keamanan & Privasi

- **`cleartextTrafficPermitted="false"`** — seluruh koneksi wajib menggunakan `HTTPS` / `WSS`.
- **`allowBackup="false"`** — data sensitif dan brankas kunci tidak di-backup ke cloud otomatis.
- **Android Keystore AES-256-GCM** — kunci API dan token MT5 disimpan sebagai blob terenkripsi dengan IV acak per item.
- **R8 / ProGuard** — aturan disertakan di `app/proguard-rules.pro` termasuk penghapusan `Log.d`/`Log.v` pada build release.
- **Zero Trackers** — tanpa SDK iklan, tanpa analitik, tanpa pelacak pihak ketiga.

---

## ⚙️ Build & Pengujian

### Prasyarat
- **Android Studio** terbaru (mendukung Gradle Kotlin DSL & JDK 17+)
- **Android SDK** sesuai konfigurasi `app/build.gradle.kts`

### Perintah Terminal

```bash
# 1. Clone repository
git clone https://github.com/RizkyEvory/MadiTrade.git
cd MadiTrade

# 2. Jalankan Unit Test mesin kuantitatif (SMC no-repaint, 7 blueprint, token bucket, dll.)
./gradlew :app:testDebugUnitTest

# 3. Build APK Debug
./gradlew :app:assembleDebug

# 4. Build APK Release (gunakan keystore milik Anda melalui environment variables)
export KEYSTORE_PATH="/path/ke/upload-key.jks"
export STORE_PASSWORD="password_keystore"
export KEY_PASSWORD="password_key"
./gradlew :app:assembleRelease
```

### Izin Android yang Digunakan
- `INTERNET` & `ACCESS_NETWORK_STATE` — komunikasi market feed, berita, kalender, FRED, dan MT5.
- `POST_NOTIFICATIONS` *(Android 13+, opsional)* — notifikasi pemantauan; aplikasi tetap berjalan penuh jika ditolak.
- `FOREGROUND_SERVICE` & `FOREGROUND_SERVICE_DATA_SYNC` — hanya aktif bila pengguna mengaktifkan *Pemantau Latar* di Pengaturan.

---

## 👨‍💻 Author & Branding

<div align="center">

### **M4DI~UciH4**
GitHub: **[@RizkyEvory](https://github.com/RizkyEvory)**  
Application ID: **`com.madi.tradepro1`**

*Dibuat dengan disiplin kode bersih, keamanan lokal, dan transparansi penuh tanpa janji profit palsu.*

</div>
