# Aurora Glow v1.7 (sebelumnya Browser Istana Pro)
APK browser Android native (WebView), package com.aurora.glow (sejak v1.9; v1.8 ke bawah com.istana.browserpro).
Fitur: address bar + gembok, tab banyak, menu titik tiga, toolbar bawah
(kembali/maju/refresh/tab/bookmark/menu), bookmark, riwayat, download,
mode desktop, sesi login tersimpan (cookie), upload file, bagikan halaman.
Build: bash build-manual.sh (aapt2+javac+d8+apksigner, tanpa Gradle).
Keystore: app/browser-istana-pro.keystore (persisten di workspace, jangan hilang;
password di keystore.properties, jangan commit/publish).
Catatan: cookie WebView Android berbagi antar-tab (bukan sesi terpisah per akun).
Update: menu Cek Update membaca latest.json di repo GitHub browser-istana-pro; rilis versi baru = upload APK ke GitHub Release lalu naikkan version_code di latest.json.
