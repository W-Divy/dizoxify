<div align="center">

# 🎵 Dizoxify

**A minimalist, Spotify-inspired Android music player — built for speed, taste, and listening together with friends.**

![Platform](https://img.shields.io/badge/Platform-Android-1ED760?style=flat-square&logo=android&logoColor=white)
![Language](https://img.shields.io/badge/Kotlin-Compose-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
![Build](https://img.shields.io/badge/APK-48%20MB%20R8%20Optimized-121212?style=flat-square)
![License](https://img.shields.io/badge/License-GPL--3.0-blue?style=flat-square)

</div>

---

## ✨ What makes Dizoxify different

- **Ultra-minimal OLED UI** — Clean `#111111` / `#121212` dark theme with `#1ED760` accents, a minimalist onboarding screen, Spotify-style **Browse all** search grid, and a streamlined **Now Playing** + synced lyrics view.
- **Exportify CSV Import + Match Review** — Move your Spotify playlists without losing songs:
  - Pick an **Exportify `.csv`** file *or* paste a public Spotify playlist link.
  - Review every match with confidence badges (`Exact` / `Check` / `Missing`).
  - Filter mismatches, manually search YouTube Music to swap any track, and import only the approved results.
- **Account-Free Jam (Listen Together)** — Host or join a synced listening party with friends using **just a display name**. No Google account required for guests.
- **Extended Recap & Analytics** — Consecutive-day listening streaks, a **monthly calendar heatmap**, artist rediscoveries (*"You played X again after months away"*), and detailed monthly recap cards.
- **US/Global Search Ranking** — Prevents anonymous regional IP feeds from hijacking search suggestions & playable typeahead cards (resolving top global/US hits via iTunes `country=US` while keeping explicit searches working for any song or language).
- **Fast R8-Optimized Release Builds** — Resource-shrunk, minified with R8, and compiled with ART Baseline Profiles (~48 MB `arm64-v8a` APK).

---

## 📥 Download & Install (Android)

1. Go to [**Releases**](https://github.com/W-Divy/dizoxify/releases) and download:
   - **`app-prod-arm64-v8a-release.apk`** *(recommended for modern Android phones)*
   - **`app-prod-universal-release.apk`** *(works on all Android architectures)*
2. Open the downloaded `.apk` on your phone and allow **Install unknown apps** when prompted.
3. Enter your display name on the minimalist onboarding screen and start listening!

---

## 🔄 Import Your Spotify Playlists (60 seconds)

1. Export any playlist as `.csv` from [exportify.net](https://exportify.net).
2. In Dizoxify, open **Library → Import Spotify Playlist → Exportify CSV**.
3. Select your `.csv` file and tap **Match & Review**.
4. Fix any flagged tracks with **Change / Search**, then tap **Import**.

---

## 🎧 Jam With Friends (No Account Needed)

1. Open **Listen Together (Jam)** from your profile/settings menu.
2. Enter a display name (no Google login needed!).
3. Tap **Create** to get a 6-character invite code, or **Join** with a friend's code/link.

---

## 🛠️ Building From Source

Requires **Android Studio** (with Android SDK API 37) and **JDK 17+**.

```bash
git clone https://github.com/W-Divy/dizoxify.git
cd dizoxify
# Configure local.properties with your Android SDK path, then:
./gradlew :app:assembleProdRelease
```

APKs are generated under `app/build/outputs/apk/prod/release/`.

---

## 🙏 Credits & License

**Dizoxify** is built on top of the open-source **BitChord** project (GNU GPL-3.0).  
Upstream core engine, playback architecture, and Listen Together backend credit belong to the BitChord contributors.

Dizoxify adds:
- Minimalist Dizoxify onboarding & Spotify-inspired dark/green UI
- Exportify CSV parser, match-review screen, and manual match correction workflow
- Account-free guest Jam identity & onboarding flow
- Extended Recap (streaks, monthly calendar heatmap, artist rediscoveries, monthly recap cards)
- US/global search suggestions & typeahead ranking improvements
- Disabled upstream update popup & R8-optimized debug-signed release fallback

Licensed under the **GNU General Public License v3.0** — see [LICENSE](LICENSE).
