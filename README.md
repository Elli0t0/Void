# Void

Local-first Android music player. Audio only, no accounts, no feeds, no analytics. English only, LTR layout (Persian lyrics render RTL per line).

Current version: 1.3.3

## Features

- Library: Home, Tracks, Artists, Albums, Folders, Genres, Playlists, Smart Playlists, Favourites
- Fast scan of local audio, incremental updates, excluded folders, minimum duration filter
- Search inside Library with recent searches and filters
- Player: mini player, full player, queue, artwork swipe, waveform seekbar, synced lyrics
- Queue: reorder, swipe remove, shuffle, repeat, sleep timer, playback speed/pitch
- 10-band equalizer with presets and AutoEQ import
- Accent colour from artwork, light/dark theme
- Backup/restore favourites, playlists and settings
- Home screen widget, Android Auto browsing

## Tech

- Kotlin, Jetpack Compose, Material 3, single activity
- Media3 ExoPlayer + MediaSessionService
- Room, DataStore, Coil
- Rust core via UniFFI: search, sorting, LRC parsing, smart shuffle, waveform, accent colour
- minSdk 26, arm64-v8a + armeabi-v7a

## Build

```bash
bash scripts/check.sh
```

Release APKs are published to GitHub Releases. Every version installs over the previous one with the same signing key.

## Versioning

Versions run `x.y.0` to `x.y.10`, then the minor version increases. The root `VERSION` file controls the version name; `versionCode = major*10000 + minor*100 + patch`.

See [CHANGELOG.md](CHANGELOG.md) for release notes.
