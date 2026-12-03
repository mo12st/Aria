# Bocchi technical audit (Phase 1)

Based on reading the code at commit 73f8e00 (3,800 lines Kotlin, 25 files). Nothing here was run on a real phone. Tests that ran: 6 JVM unit tests (LRC parser) in CI, passed.

## 1. Architecture (actual)
- Single module `app`, package `com.aria.player`. No DI, no ViewModels. State lives in Kotlin `object` singletons with Compose `mutableStateOf`: `Player`, `Library`, `Playlists`, `History`, `Plugins`, `Prefs` (DataStore), `Translation`, `Updater`.
- Playback: `PlaybackService` (MediaSessionService + ExoPlayer, Media3 1.3.1) owns the player. UI talks to it through a `MediaController` in `Player`. This is the correct Media3 split.
- Library: one MediaStore query into an in-memory list (`Library.refresh`).
- UI: Compose, big files: Home.kt 487, NowPlaying.kt 445, SettingsScreen.kt 399, Ui.kt ~250.
- Storage: DataStore (settings), JSON files (playlists, history, lyrics cache). No database.
- Network: plain HttpURLConnection for LRCLIB, MyMemory, GitHub (updates, plugin index).

## 2. Feature inventory (what exists in code)
Local playback with notification/lock-screen via Media3, shuffle/repeat/sleep timer, speed, skip silence, bass boost and virtualizer (Android audiofx), playlists + liked, history, synced and enhanced LRC + embedded USLT + LRCLIB, translation (ML Kit offline, MyMemory online with consent), 14 looks, plugins (sprite, trail), backup/restore JSON, in-app updater with SHA-256 check, EN/AR/EG with RTL, 6 launcher icons.
NOT present: real audio visualizer, equalizer (only bass/virtualizer), genre/year/track number, database, smart playlists, library health, tags editing, Spotify, queue persistence, unit tests beyond the new LRC ones, instrumented tests.

## 3. Findings (priority)
P1 Queue and position are not persisted. If Android kills the process the user loses the queue. (`Player.kt` holds nothing durable.)
P1 `Player.play()` loads the whole list as MediaItems at once. With thousands of songs this is slow and memory heavy. Should load a window around the start index and extend.
P1 `Library.refresh` re-queries and rebuilds everything each time. No incremental scan, no change observer, no duplicate/missing detection. Fine to a few thousand tracks, wasteful beyond.
P1 No test infrastructure existed. (Fixed: JUnit + CI step. Only the LRC parser is covered so far.)
P2 `Song` lacks genre, year, track number, disc, bitrate, so smart playlists/filters/health checks cannot be built on it yet. Needs the MediaStore columns added (cheap) and then a store.
P2 `Library` uses the deprecated `DATA` path column for folder exclusion. Works on API 34 for MediaStore rows but is not guaranteed forever.
P2 `Player.audioSessionId` returns constant 0, so anything that needs the real session (visualizer, EQ) cannot use it. A visualizer must tap Media3 with an AudioProcessor instead.
P2 `Player.position()` is polled every 500 ms from several composables (mini player, now playing). Acceptable, but one shared ticker is cheaper.
P2 Release builds: `isMinifyEnabled=false`; APKs we ship are debug builds signed with the stable key. Release minify/shrink is not set up.
P2 Accessibility: custom `AIcon` icons and `pressable` boxes have no content descriptions or roles in most places (e.g. nav items, mini player buttons). TalkBack would read nothing useful. Needs a pass.
P3 Strings: `tr(en, ar, eg)` works but strings are inline, not in resources; no pluralization.
P3 Dependencies are pinned mid-2024 (Compose BOM 2024.06, Media3 1.3.1, Kotlin compose compiler 1.5.14). Works; upgrading is a separate, risky task.
P3 Large UI files mix layout and logic (Home.kt, NowPlaying.kt). Splitting is possible but not urgent.

## 4. Security
- Plugins: packs are data-only (manifest + PNG), nothing executed. Download host allow-list (github.com, githubusercontent), HTTPS only, 2 MB cap, SHA-256 from the index must match. Zip entries are matched by exact name and never written by name, so path traversal is not possible. Gap found: entries were read with unbounded `readBytes()` so a small zip could inflate huge (zip bomb). FIXED: per-entry caps (64 KB manifest, 1.5 MB sheet). Remaining gap: the SHA-256 comes from the same repo as the pack, so it protects integrity in transit, not against a compromised repo. Signing the index would fix that.
- Updater: downloads APK from GitHub Releases, verifies SHA-256 when the release has one (our releases do), Android also enforces same signing key on install. Gap: if a release has no checksum it still installs (`Ready(..., verified=false)`). Should show a clear warning or refuse.
- Secrets: none in the repo. Signing key and password are GitHub Actions secrets.
- Backup JSON contains no audio and no tokens.

## 5. Audio engine assessment
ExoPlayer with audio focus, becoming-noisy handling, MediaSession: good base. Missing gapless/crossfade options, ReplayGain, a real EQ, and an AudioProcessor for the visualizer. Foreground/background robustness (service restart, Bluetooth buttons, notification actions) has not been tested on a device.

## 6. Performance
Not measured. Known risks from the code: full list sorting in composables on recomposition, all-at-once queue creation, 500 ms position polling, full-library rescan. No profiling was done and no numbers are claimed.

## 7. Database recommendation
Move to Room only when features need it (genre/year filters, smart playlists, play counts, duplicate detection, health). Plan: Track table keyed by MediaStore id + content hash fields, Playlist, PlaylistTrack, PlayEvent, Favorite, LyricsCache, with an importer that migrates the existing JSON files (keep the JSON until migration is verified, never delete user data). Estimated: large (several days of careful work). Dependency: Room + KSP (free, justified).

## 8. Roadmap
1. (done) Tests in CI, plugin zip guard.
2. Persist queue/position; windowed queue loading; extend Song with genre/year/track.
3. Accessibility labels pass.
4. Visualizer via Media3 AudioProcessor + FFT, with a low-power mode and reduced-motion respect.
5. Room migration, incremental scan, Library Health, smart playlists.
6. Export formats (TXT/CSV/JSON/M3U8).
7. Spotify bridge: blocked until he creates a Spotify developer Client ID and Spotify's current API terms are verified.
8. Branding: pending his decision on the name (Bocchi vs Aira).
