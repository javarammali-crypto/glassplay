# GlassPlay

An Android media center with a glass-style interface and a plug-in system compatible with Stremio add-ons.

## Features

- **Design:** a dark auditorium look. The background glows with a colour taken from whatever artwork is in front of you, titles are set in a condensed marquee face (Big Shoulders Display) with Figtree for everything else, and glass is kept for controls: the floating tab bar, sheets and the player.
- **Home:** full-screen featured titles that change every few seconds (with Play and Details), a Top 10 row, and rows from your add-ons' catalogs in poster and wide styles.
- **Browse:** Movies, TV Shows and Franchises tabs, catalog and streaming-service filters, and a genre picker.
- **Search** has its own tab: one grid of results from every add-on, filterable by movies or shows, with recent searches.
- **Title page:** artwork with parallax, a large Play button that resumes where you stopped, then Streams, Download, Trailer and Share. Shows list episodes by season.
- **Streams:** each stream shows its quality, size and sources at a glance, with quality filters and the best one for your connection marked.
- **Downloads:** one entry per film or show. Tap a show to see its episodes by season, with progress, play, retry and delete for each.
- **Player:** custom controls (play, skip 10 seconds, seek bar with what's loaded), double-tap either side to skip, pinch to fill the screen, a side panel for subtitles, audio tracks and speed, and a title-card loading screen while the stream starts.
- **Accounts and settings:** sign in with email or Google; settings for add-ons, theme, subtitle style and auto-picking streams.
- **Updates:** the app offers new releases when it opens, and downloads and installs them.

GlassPlay doesn't keep a watch history. It only remembers, on the phone, where you stopped each video, so Play can carry on from there.

## Stremio add-on support

GlassPlay speaks the same add-on protocol as Stremio, so add-ons built for Stremio work here:

- **Catalogs, metadata and search** from any add-on, for every content type (movies, series, TV channels, anime…).
- **Streams:** direct links (`url`, with `proxyHeaders`), torrents (`infoHash` + `fileIdx` + `sources`, or magnet links), YouTube (`ytId`) and `externalUrl`.
- **Torrents** are streamed inside the app, like Stremio's streaming server: the pieces the player needs are downloaded first, so playback starts before the download finishes and seeking works. Downloaded data is kept in the app's cache only while you watch.
- **Subtitles** from subtitle add-ons and from streams that include their own. OpenSubtitles v3, which Stremio also installs by default, is added automatically. Subtitles are downloaded before playback and only working files are offered, in your phone's language, English (and Hindi in India) plus one per other language. Pick them with the CC button in the player.

## Getting the APK

Every push to `main` builds the app on GitHub:

1. Open the repo's **Releases** page and download the latest `GlassPlay-N.apk`, or download it from the **Actions** run artifacts.
2. On your phone, open the APK and allow installing from this source when Android asks.

Each build is signed with the same key, so new versions install over old ones and keep your downloads and settings.

## Project layout

- `data/`: add-on protocol client, installed add-ons, downloads, resume points
- `torrent/`: torrent streaming engine (libtorrent) and the local server the player reads from
- `ui/`: Compose screens; `ui/theme` holds the colours, type and ambient light, `ui/components` the shared controls and cards
- `player/`: the player activity (ExoPlayer, torrents, subtitles) and its Compose controls
