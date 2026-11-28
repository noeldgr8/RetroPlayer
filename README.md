# RetroPlayer

Whatever's playing on your phone, shown as a spinning record or a ticking cassette.

RetroPlayer works with Spotify and any other music app that shows media controls. It was made for the Galaxy Z Fold, with layouts for both the cover screen and the inner screen, and it runs on any phone with Android 14 or newer.

[![Download APK](https://img.shields.io/badge/Download-APK-8B4A1F?style=for-the-badge&logo=android&logoColor=white)](https://github.com/noeldgr8/RetroPlayer/releases/latest/download/RetroPlayer.apk)

<p>
  <img src="screenshots/vinyl.png" width="200" alt="Vinyl Light theme: a record spinning on a wooden turntable, coloured to match the album">
  <img src="screenshots/cassette.png" width="200" alt="Cassette Dark theme: a tape deck with turning reels and REW, PLAY, STOP and FF keys">
  <img src="screenshots/share.png" width="200" alt="Share sheet with a Now Spinning story card">
  <img src="screenshots/crate.png" width="200" alt="Record crate showing recently played albums on a shelf">
</p>

## Features

- **Thirteen retro themes, all free:** Vinyl and Cassette, plus Studio Scope (a glowing oscilloscope), Hi-Fi Receiver (a 1970s tuning dial with VU meters), Reel-to-Reel Deck (two spoked reels winding the song across), Synth / Drum Machine (16 step keys that light up as the song plays), Portable CD Player (a disc spinning under a smoked lid), Boombox (speakers that thump and an LED equaliser), Desktop Player Skin (a late-90s media player window), Pocket Game Handheld (every song is a level on a pixel screen), Jukebox (neon, bubble tubes and a record that swaps on every skip), Valve Radio (a 1940s table radio whose valves glow as the pointer travels the dial) and Music Box (a brass cylinder plucking a steel comb while your song plays). Each has a light and a dark version that can follow your phone's light and dark mode.
- **Faked, never recorded:** waveforms, meters and lights move with a built-in signal shaped by each song. RetroPlayer never listens to your audio and never asks for the microphone.
- **Records and tapes that match the album:** each album gets its own vinyl finish (translucent, marble, splatter or picture disc) or cassette shell, picked from the cover's colours.
- **Playback controls:** play, pause, skip and seek without opening your music app.
- **Home screen widgets** in three sizes, each with its own theme.
- **Made for foldables:** separate layouts for the cover screen, the inner screen and tabletop mode, plus a one-thumb mini deck for the folded phone.
- **Share cards:** turn what's playing into a story (9:16) or post (1:1) image.
- **Record crate:** a shelf of what you've been listening to, with play counts and stats.
- **Flip the sleeve:** tap the record sleeve or cassette J-card to see the album details on the back.

## Install

1. On your phone, tap **Download APK** above (or open the [latest release](https://github.com/noeldgr8/RetroPlayer/releases/latest)).
2. Open the downloaded `RetroPlayer.apk`. If Android asks, allow your browser or Files app to install unknown apps.
3. Open RetroPlayer and follow the setup. It asks for **notification access**, which is how it sees what's playing.

> **Notification access greyed out?** Android blocks this permission for apps installed from outside the Play Store until you allow it. Go to **Settings › Apps › RetroPlayer**, tap **⋮** in the top corner, choose **Allow restricted settings**, then turn on notification access again.

To update, download the newest APK and install it over the old one. Your settings and crate are kept.

## Privacy

RetroPlayer reads only the track title, artist, album and artwork from Android's media controls. It has no account and sends nothing over the internet. Your listening history (the crate) stays on your phone, and you can turn it off or clear it in Settings.

## Build it yourself

You need [Android Studio](https://developer.android.com/studio) (2026.2 or newer, which includes JDK 21+) and the Android SDK platform 37.

```bash
git clone https://github.com/noeldgr8/RetroPlayer.git
cd RetroPlayer
./gradlew assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/`. It installs as **RetroPlayer Debug**, so it can sit next to the released app. Debug builds also include a **RetroPlayer Demo** launcher icon that plays a silent placeholder track, so you can try the app without a music app.

### Project layout

| Module | What's in it |
| --- | --- |
| `app` | Activity, navigation, onboarding and settings screens |
| `core:theme` | Colours, type and every theme's tokens |
| `core:audioviz` | The faked, song-shaped signal behind waveforms, meters and lights |
| `core:media` | Reads the current track through the notification listener |
| `core:settings` | Settings stored with DataStore |
| `core:history` | Record crate history (Room) |
| `feature:player` | Each theme's player object and layouts |
| `feature:share` | Share cards |
| `feature:crate` | Record crate screens |
| `widget` | Home screen widgets (Glance) |

Built with Kotlin, Jetpack Compose, Material 3, Glance, Room, DataStore, WindowManager and Hilt.

### Making a release

Releases are built and signed by GitHub Actions. Bump `versionCode` and `versionName` in `app/build.gradle.kts`, then push an annotated tag. The tag message becomes the release notes:

```bash
git tag -a v1.2.0 -m "What changed in this version"
git push origin v1.2.0
```

The [Release workflow](.github/workflows/release.yml) needs four repository secrets: `RETRO_KEYSTORE_BASE64`, `RETRO_KEYSTORE_PASSWORD`, `RETRO_KEY_ALIAS` and `RETRO_KEY_PASSWORD`.

## Licence

[MIT](LICENSE)
