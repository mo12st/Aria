# Bocchi visual identity: audit and design spec (Phase 1)

Status: Phase 1 of the visual-identity spec. Specification only; nothing below is implemented unless marked.

## 1. Audit (from rendered emulator screenshots of v0.3.1 plus two real-phone screenshots of v0.3.0)

| Screen | Finding |
|---|---|
| All | Default system font family fell back to serif on the user's Arabic-locale phone (fixed in 0.3.1, device-unverified). Material 3 defaults everywhere: pill chips, filled yellow accent, bordered text fields. |
| Home | Spotify-like 2-column shortcut grid, generic horizontal cards, loud saturated square placeholders. One layout repeated. No hierarchy between "continue" and "discover". |
| Library | Mostly empty page, outlined chips, list rows with generic tiles. No sense of collection. |
| Search | Outlined field plus gradient genre tiles with inset squares: reads as a template. |
| Settings | Dense Material cards, outlined fields, many equal-weight toggles. |
| Now Playing | 0.3.1: glass card plus chip circles. The spec says: limit glass, fewer borders, fewer rounded containers. Supersedes this. |
| Lyrics | 0.3.1: active-line emphasis and fades. Needs mesh/atmosphere background and per-word motion later. |
| Emulator art | Placeholder squares make every screenshot look more primitive than a real library. Test with generated album-like art (original) before judging. |

## 2. Direction: "Night editorial"

Quiet, mature, printed-matter feel. Large type, restrained colour, art does the colouring.

### Colour tokens (dark)
- ink 0 `#0A0A0C` background, ink 1 `#111114` surface, ink 2 `#1A1A1F` raised, hairline `#FFFFFF14`.
- text high `#F2EFE9` (warm off-white), text mid `#A9A59E`, text low `#6B6862`.
- Default accent: warm amber `#E8B04A` used only for the single primary action and active state. Now Playing replaces it with an accent derived from the artwork, clamped to a readable luminance range.
- Light theme: paper `#F6F3EC`, ink text `#141413`, same accent family darkened for contrast (AA checked).

### Type (sans-serif, one family plus tabular figures for time)
Display 34/38 bold, Title 22/28 semibold, Subtitle 16/22 medium, Body 14/20, Caption 12/16 with +0.2 tracking, Overline 11 caps +1.2 tracking. Arabic uses the system Arabic face at the same sizes with +2sp line height.

### Spacing and shape
4dp base grid: 4, 8, 12, 16, 24, 32, 48. Screen margin 20. Radius only three values: 4 (art in lists), 12 (art in features), full (play button). Cards without a background: content sits on the page; separation by space and hairlines, not boxes.

### Iconography
One outline set at 24dp, 1.75dp stroke feel, no emoji.

### Motion
Durations 120 (feedback), 240 (state), 420 (transition). Standard easing, no continuous animations except playback-linked ones. Respect the system "remove animations" setting (animator scale 0 disables non-essential motion).

## 3. Screen plans
- Home: greeting in Display, "Continue" as one large feature tile, "Recently played" strip, editorial "Made for you" with large numbered smart-playlist tiles, mixed grid for albums and artists, "Recently added" as a list with art left. Different layouts per section.
- Library: segmented text tabs (no outlined chips), dense list rows, sort in a bottom sheet, album grid with 12dp art.
- Search: plain underlined field, recent searches, browse by genre as typographic list.
- Now Playing: art at 12dp radius filling the width minus margin, no card behind controls, thin 3dp progress with draggable thumb on touch, title Display-sized, background = artwork colour field fading to ink. Queue and lyrics as bottom sheet and full-bleed pane.
- Lyrics: full-bleed, current line large, others quiet, soft vertical mask, background from artwork colours (cheap gradient, no live blur).
- Settings: grouped list with hairlines, section overlines, no card per group.

## 4. Implementation order
1. Tokens (colour, type, spacing, shapes) in Theme/Looks; migrate existing 14 looks onto them.
2. Shared components: Overline, SectionHeader, TrackRow, FeatureTile, TextTabs, ProgressLine.
3. Home and Library. 4. Now Playing and Lyrics. 5. Search and Settings. 6. Motion and reduced-motion. 7. Tests: token contrast unit tests, long-title and RTL screenshots, light and dark, small and large screen sizes.

## 5. Constraints kept
Compose architecture, playback logic, all features, stable signing key, package id, no new dependencies, original art only.
