# Changelog

All notable changes to NyaaAndroid, newest first. Versions follow `versionName` in
`app/build.gradle.kts`.

## [1.2.0] - 2027-01-01

### Added
- Release alerts: the app can check your saved searches every 3 hours and notify you of new
  torrents. Off by default, and each saved search can be muted.
- Export and import of favorites and saved searches as a file, in Settings.
- `nyaa.si` and `sukebei.nyaa.si` torrent links open in the app, tapped or shared into it.
- Image viewer: swipe between the images of a description, share, save, swipe down to close.
- Saved searches can be renamed, updated, muted or deleted from a long press.
- Long press to copy the magnet link or the info hash.
- Side rail and two-column lists on wide screens (landscape, tablets).
- Undo after removing a favorite.
- Search from the keyboard's search key.

### Changed
- The APK is much smaller: about 2.5 MB instead of 14.6 MB.
- The app falls back to English, not French, when the device uses another language.
- Sharing a torrent shares only its link.
- Favorites no longer show seeder and leecher counts, which were out of date.
- Faster start, torrent pages, favorites and file trees.

### Fixed
- Saved searches keep their site, sort order, quality filter and uploader.
- Updating a saved search no longer announces old torrents as new.
- Nyaa and Sukebei favorites with the same number no longer replace each other.
- A slow, outdated search can no longer replace the results of a newer one.
- The current search survives rotation and Android closing the app in the background.
- Comments show their date and line breaks.
- A failed download no longer leaves an empty `.torrent` file behind.
- Clear messages for network errors, unknown uploaders and pages the app cannot read.
- No white flash at launch in dark mode, and readable navigation bar icons in every theme.
- Better screen reader support for counts, folders, settings and dropdowns.

### Security
- Every image of a description or comment goes through the image proxy, so its host never sees
  your IP address.

## [1.1.1] - 2026-07-19

### Fixed
- Sukebei stays selected after a restart.

### Security
- Description images and comment avatars load through an image proxy.
- Links in descriptions only open web and magnet addresses; cleartext HTTP is refused.
- Torrent pages and `.torrent` files are only fetched from Nyaa and Sukebei.
- Favorites and searches are no longer sent to Android's cloud backup.

## [1.1.0] - 2026-07-19

### Added
- Optional Sukebei (18+) index, turned on from Settings.
- Save a `.torrent` file to the folder or cloud provider of your choice.
- Full-screen image viewer with zoom.

### Changed
- Settings use compact dropdowns.

### Fixed
- The list scrollbar follows scrolling smoothly.

## [1.0.0] - 2026-07-18

First public release.

[1.2.0]: https://github.com/Nagutos/NyaaAndroid/compare/1.1.1...1.2.0
[1.1.1]: https://github.com/Nagutos/NyaaAndroid/compare/1.1.0...1.1.1
[1.1.0]: https://github.com/Nagutos/NyaaAndroid/compare/1.0.0...1.1.0
[1.0.0]: https://github.com/Nagutos/NyaaAndroid/releases/tag/1.0.0
