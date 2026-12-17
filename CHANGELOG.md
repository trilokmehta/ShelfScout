# Changelog

All notable changes to this project are listed here.
Format: [Keep a Changelog](https://keepachangelog.com/en/1.1.0/). Versions follow [Semantic Versioning](https://semver.org/).

Every PR into `dev` adds one line under **Unreleased**. At release time, **Unreleased** is renamed to the new version and date.

## [Unreleased]

## [0.8.3] - 2026-12-17

### Added
- Settings has a "Check for updates" button that shows whether a newer version is out, or says why the check failed

### Changed
- Project site data deploy no longer fails on merged PRs; a push to dev refreshes it instead (#57)
- Project site shows scrollbars on the screenshot strip and phone tabs (#55)
- Project site data refreshes on repo events (pushes to dev, merged PRs, releases) because the timer does not run on GitHub (#53)
- Project site data refreshes every 10 minutes again: the refresh schedule is moved to an offset minute so GitHub registers it (#51)
- Project site screenshots auto-slide and show a placeholder when a screenshot is missing (#49)
- README links to the project site and live dashboard (#45)
- Project website works on phones: tighter layout, stacked nav and controls (#47)

## [0.8.2] - 2026-12-17

### Added
- Project website on GitHub Pages (`docs/`): live project dashboard with commits, PRs, issues, branches, CI runs, releases and contributors, refreshed from GitHub (#37)
- Project website shows GitHub data from a snapshot refreshed every 10 minutes, so visitors no longer hit GitHub's rate limit (#42)

### Fixed
- Update dialog explains when an install can't be updated in place (signed with a different key, e.g. a debug build) instead of a vague "package appears to be invalid" error

## [0.8.1] - 2026-12-16

### Changed
- Update prompt: cleaner layout with version and "What's new", a large percentage while downloading, and a clear error if the installer cannot open
- Update download shows one progress notification that turns into "ready to install"
- Status bar icons follow the app's Theme setting (light or dark) instead of only the phone's theme

### Fixed
- Update Install button now opens the installer (the update file was not exposed to the installer)
- After allowing installs in Settings, the update dialog now updates its button without restarting the app

## [0.8.0] - 2026-12-16

### Added
- Trending: "Suggested for you" row, based on the genre or mood you open most

### Fixed
- Shelf books show their cover again when the saved cover file is missing (falls back to the Open Library cover by ISBN)

## [0.7.0] - 2026-12-16

### Added
- In-app update: Download fetches the new APK inside the app with a progress bar, then Install opens the system installer

## [0.6.1] - 2026-12-16

### Added
- Free books reader has a light/dark mode switch in the top bar; its thumb icon changes between sun and moon

### Fixed
- Free books reader no longer shows stray marks such as a lone "I" or "v" from page layout
- Free books language and sort fields are now the same height and stay on one line

### Changed
- Free books reader title is bold; Free books header title, subtitle and "Browse by category" are bolder
- Free books reader has more space between paragraphs

## [0.6.0] - 2026-12-15

### Added
- Free books library: public domain books from Project Gutenberg (Open Library fallback) with categories, search, sort, language filter, Surprise me, an in-app reader with keep-offline and reading progress, "Continue reading" on Home, and a "Free" badge in book details (#11)
- My Shelf for books you own: a Shelf segment in Wishlist with cover shelves, list view, search, sort, status and shelf filters, "I bought it" on wishlist and found books, "Add to shelf" from book details, a Home card, and "On your shelf" badges when scanning (#7)
- Marking a book Purchased from the status menu now puts it on My Shelf, and books already marked Purchased are added on open (#7)
- My Shelf covers show whole book covers on wooden shelf planks, with a count per shelf (#7)
- Free books mood chips (Cozy, Adventurous, Thoughtful, Spooky, Romantic, Funny), a "Free" badge on Discover and Trending results with a "Free only" filter, Trending "Add to shelf" in book details, and ISBN lookup in the My Shelf "Add a book" search (#7, #11)
- Trending tab Books | Authors toggle: trending and best-rated authors (genre and mood filters), author pages with bio and popular books (#10)
- Search suggestions while typing in Discover: past searches, wishlist and found books, then Open Library, plus a "Did you mean" hint when nothing matches (#9)
- Music tab in the bottom bar (placeholder screen) and a Wishlist bookmark icon in the header beside Settings (#12)
- Study music: streamed lofi, rain, piano and ambient tracks from a public playlist manifest (licence and source shown per track), background playback with lock-screen controls, a mini-player, sleep timer (15/30/60 min), a black and white Music theme, a Home card, and a Wi-Fi-only streaming option in Settings (#8)
- In-app update prompt: checks the latest GitHub release on launch and offers the APK download
- Main guard: PRs into main must come from dev or hotfix/*
- CI (build, tests, lint, secret scan), signed APK releases on tags, recognition unit tests, dev/main branch workflow with auto-merge

### Removed
- Auto-merge workflow: PRs into dev are merged by hand
