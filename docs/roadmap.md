# Roadmap to v1.0

Goal of v1.0: a stable, documented product. The tablet runs for days without a restart, the alarm is reliable,
installation works from the documentation alone and the repository is ready for public use.

## v0.9.x – Polish and feature freeze

- [x] Universal APK for Android 4.1 and newer, any resolution; new application id `io.github.bentohub`.
- [x] Location set in the bridge configuration (`set-location`) instead of a fixed city.
- [x] Automatic night mode by default (light sensor with screen brightness, or sunset).
- [x] UI review rounds: scrolling settings, portrait hub, empty states, calm top bar, no jargon.
- [x] Repository structure, English documentation, MIT license.
- [ ] One button component with primary, tonal and text styles at 44 units.
- [ ] Segmented controls for PC/tablet audio, music/radio and ambient sounds.
- [ ] Empty states with an icon and an action.
- [ ] Feature freeze: after this point only fixes, text and documentation.

## v0.9.x – Real-world testing

- [ ] 24-hour soak test: memory and CPU sampled every 30 minutes; PSS stays below 30 MB without growth.
- [ ] Real morning alarm with tone and radio, including snooze.
- [ ] Gmail and Google Calendar verified end to end on the Hub and Tasks screens.
- [ ] Bridge stays at or below 30 MB over 24 hours; daily internet usage recorded.
- [ ] Test on at least one current Android version and one portrait-only phone-sized screen.

## v0.9.x – User documentation

- [ ] Screenshots of each screen and theme in `assets/`.
- [ ] Troubleshooting and FAQ expanded from real installs.
- [ ] Specification updated to the v1.0 state.

## v1.0.0 – Release

- [ ] `versionName` 1.0.0.
- [ ] Signed `bento-hub-16-en.apk` and `bento-hub-16-sr.apk`, BentoBridge ZIP and SHA-256 checksums attached to a GitHub Release.
- [ ] Annotated tag `v1.0.0` with release notes taken from the changelog.
- [ ] Repository description and topics on GitHub.

## After v1.0 (ideas)

- Bridge for Linux and macOS (media control through MPRIS and AppleScript).
- English UI translation.
- Configurable hub cards.
