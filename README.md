# 🎵 Dizoxify

A small, fast Android music player with a Spotify-inspired dark UI. Built for speed and listening together with friends — no accounts or sign-ups required.

## ✨ Features

- **OLED Dark UI:** Near-black interface (`#111111` / `#121212`) with Spotify-inspired green accents (`#1ED760`).
- **Synced Lyrics:** Follow along with synchronized song lyrics.
- **Spotify Playlist Import:** Import playlists using Exportify `.csv` files or public Spotify playlist links.
- **Match & Review:** Every imported track is reviewed and categorized as `Exact`, `Check`, or `Missing`. Manually fix flagged matches before importing.
- **Jam Mode:** Listen together with friends without creating accounts. Just choose a display name.
- **Music Recap:** Track listening streaks, explore monthly activity through heatmaps, and rediscover artists.
- **Global Search Ranking:** Search suggestions prioritize US/global popularity instead of being biased by your IP location.
- **Optimized Builds:** R8-minified and Baseline-Profiled release builds.
- **Lightweight APK:** Approximately 48 MB for `arm64-v8a`.

## 📲 Installation

1. Visit the project's **[Releases](https://github.com/W-Divy/dizoxify/releases)** page.
2. Download `app-prod-arm64-v8a-release.apk` or the universal APK.
3. Enable **Install unknown apps** on your Android device if prompted.
4. Install Dizoxify.
5. Choose a display name and start listening!

## 🎧 Import Spotify Playlists

Dizoxify supports importing Spotify playlists while giving you control over song matching.

### Using Exportify CSV

1. Visit [exportify.net](https://exportify.net).
2. Export your Spotify playlist as a `.csv` file.
3. Open Dizoxify.
4. Navigate to **Library → Import Spotify Playlist → Exportify CSV**.
5. Select your exported CSV file.
6. Tap **Match & Review**.
7. Review the matching results:
   - `Exact` — Match found.
   - `Check` — Match requires manual verification.
   - `Missing` — No suitable match found.
8. Fix flagged tracks manually.
9. Tap **Import**.

Your playlist is now in your Dizoxify library.

## 👥 Listen Together (Jam)

Enjoy music with friends without requiring everyone to create an account.

1. Open **Listen Together (Jam)**.
2. Enter your display name.
3. To host a session, select **Create** and share the generated code.
4. To join a session, select **Join** and enter your friend's code.

That's it. No registration required.

## 🛠️ Build from Source

### Requirements

- Android Studio
- Android SDK API 37
- JDK 17 or newer
- Git

### Clone the repository

```bash
git clone https://github.com/W-Divy/dizoxify.git
cd dizoxify
```

### Build the production release

```bash
./gradlew :app:assembleProdRelease
```

The release APK will be generated inside the app's build output directory.

## 🙌 Credits

Dizoxify is a fork of **[BitChord](https://github.com/W-Divy/dizoxify)** (GPL-3.0).

The original BitChord project provides:
- Music playback engine.
- Jam backend.

Dizoxify adds and extends:
- Custom Spotify-inspired UI.
- Spotify playlist import and match/review workflow.
- Guest identities for Jam sessions.
- Extended listening Recap.
- Search ranking improvements.

## 📄 License

Dizoxify is licensed under the **GNU General Public License v3.0 (GPL-3.0)**.

See the [`LICENSE`](LICENSE) file for details.
