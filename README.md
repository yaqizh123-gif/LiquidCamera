# Liquid Camera (Android Native)

Aplikasi kamera Android native berbasis **Kotlin + Jetpack Compose + CameraX** dengan tampilan *Liquid Glass* (glassmorphism transparan) yang ringan dan otomatis menyesuaikan fitur dengan kemampuan hardware HP.

## Fitur Utama
- **UI Liquid Glass**: Top status bar pill, bottom control transparan, dan popup menu grid (`FLASH`, `DEPTH`, `TIMER`, `EXPOSURE`, `ASPECT`, `NIGHT MODE`, `GRID`, `LEVEL`, `FORMAT`, `4K VIDEO`).
- **Auto Hardware Detection**: Fitur yang tidak didukung HP (misal `4K`, `Night Mode`, `Depth/Bokeh`, `0.5x/5x Zoom`, `Flash`) otomatis disembunyikan.
- **Anti-Bug Flash**: Menggunakan `CameraX` resmi sehingga sinkronisasi AE/AF dan flash saat mengambil foto stabil di berbagai merek HP.
- **Ringan**: Tanpa library berat, langsung menggunakan CameraX & Jetpack Compose.

## Cara Build APK di GitHub (Otomatis)
1. Ekstrak file ZIP ini dan upload isinya ke repositori GitHub baru (branch `main`).
2. Buka tab **Actions** di repositori GitHub Anda.
3. Workflow **Build Liquid Camera APK** akan berjalan otomatis.
4. Setelah selesai (centang hijau), klik workflow tersebut lalu unduh file **LiquidCamera-APK** di bagian **Artifacts**.
