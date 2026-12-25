# NOOR | نور

A Persian-first, responsive audio and editorial experience with a restrained, formal visual identity.

## Current implementation
- Persian RTL interface with responsive layouts
- Refined dark / light appearance modes
- Accent palette and Persian font selection
- Existing audio player and catalogue area retained
- Installable PWA foundation
- In-app administration workspace for non-audio content
- Custom sections: create, edit, hide/show, reorder and delete
- Quick-action buttons: create, edit, hide/show, reorder and delete
- Appearance controls: theme, accent, Persian font, spacing and editable homepage branding / headline
- JSON settings export/import for moving the configuration between devices

## Administration
Open the **مدیریت** button in the header.

The administration workspace currently stores its configuration in the browser's local storage. This means changes apply to the current browser and device only. Export a backup from the **پشتیبان** tab before clearing browser data or moving to another device.

This is a local customization workspace, not yet a secure multi-user CMS. For public administration across devices, a protected server-side admin account and database/API must be added before launch.

## Custom sections and buttons
Create sections for biography, writings, teachings, image galleries, announcements or any other editorial content. Each section can be placed above or below the audio area. Audio files and the existing audio catalogue are intentionally not part of this administration release.

Quick-action destinations can point to an existing section using its anchor (for example `#section-example`) or to a full HTTPS URL. The section manager shows each generated anchor.

## Audio source configuration
The audio catalogue remains in `tracks.json`. A future public direct HTTPS audio URL can be supplied there without redesigning the interface. A normal cloud-sharing page is not necessarily a direct media URL.

## Local development
Serve this folder over HTTPS or localhost for service-worker and installable PWA behavior. Opening `index.html` directly from a file manager may limit browser features.

## Next engineering stages
1. Test the current interface on real Android devices and different screen sizes.
2. Connect a secure remote content-management backend if changes must appear for all visitors and devices.
3. Add the native Android build and system media controls.
4. Verify hosting and deployment before publishing a public app URL.

## Native Android application

The repository also contains a native Kotlin + Jetpack Compose Android app. The local audio player uses Android's document picker and Media3 playback service. Local audio stays on the device.

### Online content catalog

The native app reads `catalog.json` from GitHub Pages:
`https://sardardiiba-cyber.github.io/noor-audio/catalog.json`

Edit this file to publish or update online items; a new APK is not required for catalog content changes. The app caches the last successfully fetched catalog on the device. When offline, it can show that cached list, but a not-yet-downloaded audio/PDF file still needs an internet connection.

Example catalog item:

```json
{
  "id": "sample-audio-001",
  "title": "عنوان فایل",
  "description": "توضیح کوتاه",
  "category": "سخنرانی",
  "type": "audio",
  "url": "https://example.org/media/sample.mp3",
  "fileName": "sample.mp3"
}
```

Allowed `type` values: `audio`, `pdf`, `file`. Use stable unique IDs and public HTTPS file URLs. For PDF entries, use a `.pdf` filename. Do not put private tokens or secret links in this public JSON file.

### Native Android build

GitHub Actions builds a debug APK on pushes to `main`. Open the **Build NOOR Android APK** workflow, select a successful run, and download the `noor-android-debug` artifact. The current download screen tracks Android DownloadManager transfers saved under `Downloads/NOOR`.


### Offline reading pages

The catalog also supports `type: "page"`. Page text is part of the catalog JSON itself, so the latest successfully fetched page content remains readable offline with the cached catalog. Example:

```json
{
  "id": "welcome-page",
  "title": "معرفی نور",
  "description": "معرفی کوتاه برنامه",
  "category": "معرفی",
  "type": "page",
  "content": "متن کامل این صفحه در این قسمت قرار می‌گیرد."
}
```

For `page` entries, `url` is not required. Keep page text reasonably sized; large PDFs and audio should remain downloadable files instead of being embedded in the catalog.
