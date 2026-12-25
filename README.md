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