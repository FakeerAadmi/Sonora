# Sonora

> *Because paying a monthly subscription to listen to your own music on your own Raspberry Pi felt slightly absurd.*

**Sonora** is a native Android (Jetpack Compose + Media3 ExoPlayer) music player that bridges your self-hosted **Navidrome / Subsonic** library on a Raspberry Pi with **YouTube Music** streaming, offline caching, hardware DSP audio effects, and an on-device taste engine — all wrapped in an OLED-black, 120Hz gesture-driven UI.

---

## Why Sonora Exists

It started with a simple question: *"Why does my home music setup need three different apps, two broken AirPlay bridges, and a prayer?"*  
Sonora puts everything in one place:

- **Your Pi Library (Navidrome / Subsonic):** Full library, albums, artists, playlists, favorites, LAN + Tailscale automatic fallback, and remote `startScan` triggers.
- **YouTube Music Integration (Ad-Free):** Stream directly via InnerTube (`WEB_REMIX` + `ANDROID_MUSIC` / `IOS_MUSIC`), search live, browse Liked songs, and switch between your **Pi Server** and **YouTube Music** mid-song with a single tap on the top SVG source switcher.
- **Complete the Album:** Ever opened an album in your library and realized you only downloaded 2 tracks out of 12? Sonora automatically finds the missing tracks from that album and lets you stream or **+ Add** them straight into your local Sonora database.
- **Auto-Fetch Missing Album Art:** On-device HD (1200×1200) artwork fetching via iTunes Search for untagged albums and tracks.

---

## Features Under the Hood

### 1. 120Hz 3-Detent Now Playing & Split-Screen Queue
- **3-Detent GPU Drawer (`0.0f ↔ 0.50f ↔ 1.0f`):** Swipe up to reveal 5 queued tracks with seamless edge-to-edge artwork expansion, or swipe again on the top half to collapse into a floating mini-player + fullscreen queue.
- **True Split-Screen Queue Scrolling:** At the middle `0.50f` detent, scrolling inside the queue moves *only* the track list while keeping the artwork and controls locked.
- **M3 Expressive Wavy Seekbar:** Live animated waveform that waves only while audio is actively playing, with zero shadow trails.
- **Full-Screen Immersive Lyrics:** Dynamic album-tinted gradient background, synced tap-to-seek lyrics via **LRCLIB**, and an SVG lyric-source picker.
- **Track Insights & Audio Specs:** Tap any song title in Now Playing to inspect codec, bitrate, sample rate, file size, artist bio, similar artists, and multi-source *"Did You Know?"* trivia (Navidrome + Wikipedia + iTunes).

### 2. Sonora Pro & Audio DSP
- **5-Band Hardware Equalizer + Bass Boost + LoudnessEnhancer** (`AudioEffectsManager`)
- **Smooth Fade on Play/Pause**, **Crossfade (2s/4s/6s)**, **Sleep Timer with 15s Fade-Out**, **A–B Loop**, **Gapless Playback**, **Skip Silence**, **Mono Audio**, **Stereo Balance**, and **Audio Focus Ducking**.
- **Appearance Customization:** `Rounded Square`, `Rotating Vinyl` (spins while playing!), or `Full Blur` artwork, backdrop intensity (`Pure OLED` to `Vibrant`), accent themes, and scrolling title marquee.

### 3. On-Device Taste & Queue Intelligence (`UserTasteEngine`)
Zero cloud tracking, 100% local behavioral scoring:
- Learns from **completions** (`>= 45s` or `60%`), **early skips** (`< 15s`), **time-of-day affinity**, and **recency cooldowns**.
- Powers **Your Smart Mix**, **On Repeat**, **Rediscover** Home shelves, **Smooth Flow** queue reordering (artist-spacing + duration smoothing), and **Autoplay Endless Radio** (configurable: *Same Source Only* or *Mix Pi + YTM*).

### 4. Instant Launch & Offline-First
- **Home Screen Cache (`library_cache.json`):** Instant cold-start rendering with background refresh + an M3 Expressive morphing loader.
- **Persistent Queue:** Restores your queue and current track across restarts.
- **Offline Storage Cap:** Configurable `2 GB` / `5 GB` / `10 GB` / `Unlimited` cap with automatic LRU cache eviction.

---

## Tech Stack
- **Language / UI:** Kotlin, Jetpack Compose, Material 3, Coil, Palette
- **Audio Engine:** AndroidX Media3 (`ExoPlayer`, `MediaSessionService`), `Equalizer`, `BassBoost`, `LoudnessEnhancer`
- **Networking / Metadata:** OkHttp, Subsonic/Navidrome REST API, InnerTube API, LRCLIB, Wikipedia REST API, iTunes Search API

---

## Building Locally
```bash
git clone https://github.com/FakeerAadmi/Sonora.git
cd Sonora
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

*Built with questionable sleep schedules and an unhealthy appreciation for lossless audio.*
