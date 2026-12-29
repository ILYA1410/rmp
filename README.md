# RMP · Ranking Music Playlist

An offline Android music player for people who want more than a favorites button. Give each track one of six ranks, then build an ordered playlist or shuffle a mix that updates with your library.

**[Download RMP for Android](https://github.com/ILYA1410/rmp/releases/latest/download/RMP.apk)** · [Release notes](https://github.com/ILYA1410/rmp/releases/latest) · Android 8.0 or later

<p>
  <img src="library.png" width="43%" alt="RMP in dark mode with all six ranks visible">
  <img src="mix.png" width="43%" alt="Creating a light mode mix of Legendary and Ultra rare ambient tracks">
</p>

*English interface previews using sample tracks.*

## Start listening

1. Tap the gear and select **English** if the app opens in Russian. Settings also includes Dark, Gray and Light themes, a five-band equalizer and an offline guide under **About**.
2. Choose a music folder. RMP reads embedded metadata and scans subfolders. Use **Folder → Refresh library** after adding new files.
3. Tap a badge to change a rank. New tracks start at **Common**. The other ranks are **Uncommon**, **Rare**, **Super rare**, **Ultra rare** and **Legendary**.
4. Open **⋮ → Tags and rank** to edit metadata. Use commas to separate custom tags.
5. Filter by rank, genre, year, artist, album or custom tag. Tap **+** to save the results.

**Playlists** keep a fixed selection in the order you set with the arrows. **Mixes** save the filters and shuffle matching tracks on each launch. For example, select Ambient and the two highest ranks to make a mix that changes as you rate new tracks.

## Files and privacy

RMP has no internet permission. Library edits, ranks, custom tags and lists are stored locally for each folder. Clearing app data or uninstalling RMP removes these changes. Exporting a copy writes supported standard tags to a new file and leaves the original intact. Custom tags and ranks stay in RMP.

Playback uses Android MediaPlayer with background controls. Supported formats include MP3, Ogg, FLAC, M4A and WAV. Codec availability, tag writing and equalizer support depend on the file and device.

## Build from source

Use JDK 17, Android SDK Platform 35 and Gradle 8.11.1. Open the project in Android Studio or run `gradle :app:assembleDebug` at the repository root. The debug APK is written to `app/build/outputs/apk/debug/`. Local builds use a different signing key from the release APK.

The Android service handles playback and audio effects. The bundled WebView interface runs from local assets. Metadata editing uses [Kyant's TagLib bindings](https://github.com/Kyant0/taglib). [Russo One](https://github.com/google/fonts/tree/main/ofl/russoone) is distributed under the [SIL Open Font License](app/src/main/assets/OFL.txt).

---

## [RMP 1.2 — Ranking Music Playlist](https://github.com/ILYA1410/rmp/releases/tag/v1.2) · [Latest](https://github.com/ILYA1410/rmp/releases/latest)

[ILYA1410](https://github.com/ILYA1410) · [v1.2](https://github.com/ILYA1410/rmp/tree/v1.2) · Android 8.0+

[**Download RMP.apk**](https://github.com/ILYA1410/rmp/releases/download/v1.2/RMP.apk) and install it over version 1.1 to keep your library. Open Settings to choose English or Russian.

- Start playback as soon as the folder listing is ready. RMP fills in tags and durations in the background.
- Refresh large libraries faster. RMP caches metadata locally and checks file size and modification time to identify changes.
- Scroll through thousands of tracks without rendering every card at once. The playlist picker uses the same approach.

The APK signature and browser interface tests passed, including a test with 3,000 sample tracks. Import speed on physical Android storage has not been measured.

**SHA-256** `2835a7750e26eaca35705bf5649e861182a0e1da6575614ef4953cd2cabf1028`

<details open>
<summary><strong>Assets · 3</strong></summary>

| File | Download |
| --- | --- |
| [RMP.apk](https://github.com/ILYA1410/rmp/releases/download/v1.2/RMP.apk) | Android installer · 2.47 MB |
| [Source code (zip)](https://github.com/ILYA1410/rmp/archive/refs/tags/v1.2.zip) | ZIP archive |
| [Source code (tar.gz)](https://github.com/ILYA1410/rmp/archive/refs/tags/v1.2.tar.gz) | TAR.GZ archive |

</details>
