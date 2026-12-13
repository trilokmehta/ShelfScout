# ShelfScout — BookFinder

100% offline-first Android book scanner. **Search online. Save locally. Scan offline. Find books visually.**

## Status
Phase 1 (foundation + discovery + wishlist) + OCR Proof of Concept (photo scan + live scan) implemented in Kotlin + Jetpack Compose.

## Tech stack
- **Language:** Kotlin
- **UI:** Jetpack Compose + Material3
- **Architecture:** MVVM + Repository, manual DI (`ServiceLocator`)
- **Database:** Room / SQLite (entities: Book, WishlistEntry, FoundBook, ScanHistory)
- **Preferences:** DataStore
- **Discovery:** Open Library API (Retrofit + kotlinx.serialization)
- **Camera:** CameraX
- **OCR:** ML Kit `text-recognition-bundled` (model bundled in APK — works offline)
- **Barcode:** ML Kit `barcode-scanning-bundled`
- **Images:** Coil (covers cached to app-private storage)
- **Background:** WorkManager (wired, ready for Phase 5)

## Privacy (non-negotiable)
No backend, no Firebase, no cloud DB, no auth, no analytics, no ads, no image uploads. The only network use is Open Library search + cover downloads you explicitly choose. Wishlist, scans, photos and found books never leave the device.

## Build
1. Open the folder in **Android Studio** (Giraffe or newer, Kotlin 1.9.22, AGP 8.5).
2. Create `local.properties` pointing to your Android SDK:
   ```
   sdk.dir=<path to your Android SDK>
   ```
3. Sync project, then run on a device/emulator (API 24+, target 36).
4. Grant **Camera** permission when scanning.

> This machine has the Android SDK but no Gradle distribution, so compilation must be done in Android Studio (it downloads Gradle automatically).

## Modules
- `:app` — UI, data layer, Open Library integration, scanner screens
- `:recognition` — UI-independent OCR engine: preprocess → ML Kit OCR → text normalization → wishlist matching (60% title / 25% author / 15% ISBN weighted) → confidence scoring (strong ≥90, possible 70–89) → bounding boxes

## Screens
- **Home:** dashboard stats, recently added, quick actions (Live/Photo scan, search)
- **Discover:** Open Library search by title/author/ISBN/publisher, book details, add to wishlist
- **Wishlist:** search, filter by status, sort by date/title, mark found/purchased/looking, remove
- **Scan:** Live Scan (CameraX + ImageAnalysis frame analysis + overlay) and Photo Scan (capture → OCR → match → highlight on photo)
- **Found Books / Settings:** stubs (Phase 6)

## Recognition pipeline
`Camera/Image → Image preprocessing → ML Kit OCR (bounding boxes) → TextNormalizer → WishlistMatcher → ConfidenceScorer → MatchResult with boxes`

Match levels: Strong (green, ≥90), Possible (amber, 70–89), hidden (<70). Thresholds configurable via `ConfidenceScorer`.

## Offline
ML Kit `-bundled` models ship inside the APK; OCR, matching and highlighting run entirely on-device with no network. Covers are downloaded to app-private storage and remain available offline.