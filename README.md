# NOOR AUDIO | نور

A lightweight, installable audio-player web app with a luxury, spiritual and modern visual direction.

## Current status
- Responsive player interface for mobile and desktop
- Playlist, search, favourites and playback controls
- Playback speed, seek bar, 15-second skip, repeat and sleep timer
- PWA manifest and service worker
- Audio sources are configured in `tracks.json`, so a future direct HTTPS URL can be added without redesigning the app

## Run locally
Open `index.html` in a modern browser. For PWA installation and service-worker support, serve this folder over HTTPS or localhost.

## Add or replace audio
Edit `tracks.json`. Each track has:
- `id`: unique identifier
- `title`: display title
- `artist`: subtitle / speaker
- `duration`: optional display duration
- `src`: direct audio URL or a path inside this repository
- `cover`: optional cover image URL

Example:
```json
{
  "id": "talk-001",
  "title": "عنوان فایل صوتی",
  "artist": "نام گوینده",
  "duration": "",
  "src": "https://example.com/audio.mp3",
  "cover": ""
}
```

The audio URL must be publicly reachable without an interactive login and should support byte-range requests for reliable seeking. A normal cloud-sharing webpage is usually not a direct audio URL.

## Important
This repository currently contains the application source. The previously supplied MP3 is not yet committed as a binary asset, so the sample entry is intentionally marked as unavailable until its file or a direct URL is added. No cloud account credentials or private tokens should ever be placed in this repository.

## Roadmap
1. Add and verify the first audio asset.
2. Test playback on Android browsers and installed PWA.
3. Add native Android packaging and lock-screen / notification media controls.
4. Add a simple remote catalogue workflow so audio metadata and links can be updated without redesigning the app.
