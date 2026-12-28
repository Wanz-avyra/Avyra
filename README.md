<div align="center">

<img src="assets/avyra-logo.png" alt="Avyra app icon" width="160" height="160" />

<h1>Avyra</h1>
<h3>A modern YouTube Music client with Obsidian Liquid Glass design for Android</h3>

<p>
  <a href="https://github.com/Wann-sr/Avyra/releases/latest"><img src="https://img.shields.io/github/v/release/Wann-sr/Avyra?style=for-the-badge&labelColor=0a0c12&color=8fa8ff" alt="Latest release" /></a>
  <a href="https://github.com/Wann-sr/Avyra/blob/avyra/rombak-14.2.31/LICENSE"><img src="https://img.shields.io/github/license/Wann-sr/Avyra?style=for-the-badge&labelColor=0a0c12&color=6fe3ff" alt="License" /></a>
  <a href="https://github.com/Wann-sr/Avyra/releases"><img src="https://img.shields.io/github/downloads/Wann-sr/Avyra/total?style=for-the-badge&labelColor=0a0c12&color=a844ff" alt="Downloads" /></a>
</p>

<p>
  <a href="https://github.com/Wann-sr/Avyra/releases/latest/download/Avyra-Glass.apk"><b>Download Latest APK</b></a> ·
  <a href="https://github.com/Wann-sr/Avyra/releases">All Releases</a> ·
  <a href="https://github.com/Wann-sr/Avyra/issues">Report an Issue</a>
</p>

</div>

---

> [!WARNING]
> <details>
>   <summary>Using Avyra to access YouTube Music may violate YouTube's Terms of Service.</summary>
>   <p>You use Avyra at your own risk. You are solely responsible for any consequences. Avyra contributors are not liable for any damages, claims, or actions against your account.</p>
> </details>
>
> YouTube Music is region-restricted. If the service is unavailable in your region, you may need a [VPN or proxy in a supported region](https://one.one.one.one/) or [custom DNS](https://developers.cloudflare.com/1.1.1.1/setup/).

## Highlights

- **Obsidian Liquid Glass UI** — Pure OLED black canvas with frosted smoked-glass surfaces, crisp typography, and subtle rim highlights inspired by modern iOS glass design.
- **Dynamic Artwork Accents** — Accents, ambient washes, mini-player borders, and glass rims adapt dynamically to the currently playing track's album art (with an Obsidian Sapphire `#8FA8FF` fallback when idle).
- **Real-Time 120Hz Sliding Navigation Pill** — Zero-allocation horizontal drag tracking lets the glass capsule glide 1:1 with your finger and snap smoothly with spring physics.
- **Edge-to-Edge Page Transitions** — Symmetric side-by-side slides with zero overlap between screens and pages.
- **Dynamic Island & Lock Screen Lyrics** — Floating pill overlay and full-screen lock screen lyrics with crisp white word-level karaoke flow, smooth GPU shrink/grow line transitions, and strict clipping below the clock.
- **Realistic Animated Streak Flames (5 Ranks)** — Multi-layered organic fire animation that evolves as your listening streak grows:

| Rank | Days | Flame | Color |
| :---: | :---: | :--- | :--- |
| **1** | 1–30 | Ember · Orange Flame | `#FF6B0A` |
| **2** | 31–60 | Plasma · Purple Flame | `#9C3CFF` |
| **3** | 61–90 | Cobalt · Blue Flame | `#1E90FF` |
| **4** | 91–180 | Crimson · Ruby Flame | `#FF2447` |
| **5** | 181+ | Eternal · White-Gold Flame | `#FFBE26` |

## Features

- Ad-free YouTube Music playback without requiring sign-in
- Built-in **in-app updater** pulling signed releases directly from GitHub Releases
- Real-time synced **word-level lyrics** with translation & romanization
- **Dynamic Island** floating overlay with customizable styles and effects
- **Lock Screen Lyrics** with mini player controls and sleep timer
- **Listener Profile, XP, Levels, Daily Missions, Streaks & Wrapped** stats
- **Shazam-powered music recognition**
- **Offline downloads**, queue management, equalizer, and sleep timer
- **Listen Together** real-time shared playback
- **Discord Rich Presence** and Last.fm / ListenBrainz scrobbling
- Casting support (Google Cast, F-Cast, SONOS, DLNA)
- Backup, restore, and playlist import from multiple services
- Multi-language support (including Indonesian & English)

## Download

### Android
<sub>Android 7+ · Signed release APK · Updates automatically from inside the app</sub>

<p>
  <a href="https://github.com/Wann-sr/Avyra/releases/latest/download/Avyra-Glass.apk">
    <img src="https://img.shields.io/badge/Download-Avyra--Glass.apk-8FA8FF?style=for-the-badge&logo=android&logoColor=white&labelColor=0a0c12" alt="Download Avyra-Glass.apk" />
  </a>
</p>

1. Download **`Avyra-Glass.apk`** from the [latest release](https://github.com/Wann-sr/Avyra/releases/latest).
2. Install the APK on your Android device (allow installing unknown apps if prompted).
3. Future updates can be installed directly from inside **Avyra**.

## Build via GitHub Actions

Signed release APKs are built automatically on GitHub Actions using `:androidApp:assembleStandardRelease` and published to [GitHub Releases](https://github.com/Wann-sr/Avyra/releases).

## Special Thanks & Credits

**Avyra** is a customized fork built on top of **[Metrolist](https://github.com/MetrolistGroup/Metrolist)** and is licensed under **GPL-3.0**.

<table>
  <thead>
    <tr>
      <th align="center">Project</th>
      <th align="center">Contribution</th>
    </tr>
  </thead>
  <tbody>
    <tr>
      <td align="center"><a href="https://github.com/MetrolistGroup/Metrolist">Metrolist</a></td>
      <td>Upstream open-source YouTube Music client base (GPL-3.0)</td>
    </tr>
    <tr>
      <td align="center"><a href="https://github.com/MetrolistGroup/innertubex">InnerTubeX</a></td>
      <td>YouTube streaming engine</td>
    </tr>
    <tr>
      <td align="center"><a href="https://github.com/aleksey-saenko/MusicRecognizer">MusicRecognizer</a></td>
      <td>Music recognition via Shazam API</td>
    </tr>
    <tr>
      <td align="center"><a href="https://github.com/MetrolistGroup/metroserver">metroserver</a></td>
      <td>Listen Together real-time synchronization backend</td>
    </tr>
    <tr>
      <td align="center">Lyprio</td>
      <td>Lyrics provider</td>
    </tr>
  </tbody>
</table>

> [!WARNING]
> **Legal Disclaimer:** Avyra is not affiliated with, funded, authorized, or endorsed by YouTube, Google LLC, or any of their affiliates and subsidiaries. All trademarks and service marks belong to their respective owners.

<div align="center">

**Avyra · Built by [Wann-sr](https://github.com/Wann-sr/Avyra)**

</div>
