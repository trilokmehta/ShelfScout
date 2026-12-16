<div align="center">

<img src="docs/logo.svg" alt="ShelfScout logo" width="132" height="132" />

# ShelfScout

**Point your camera at a bookshelf. Find the books you're hunting for.**

**Powered by [Erpli](https://erpli.com)**

**🌐 [Project site and live dashboard](https://trilokmehta.github.io/ShelfScout/)**

An offline-first Android app that spots the titles on your wishlist in a live camera view, in a photo, or by barcode, so you never walk out of a bookshop wondering whether you missed one.

![Platform](https://img.shields.io/badge/platform-Android%207.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-1.9.22-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?logo=jetpackcompose&logoColor=white)
![Offline first](https://img.shields.io/badge/scanning-100%25%20on--device-558B2F)
![No tracking](https://img.shields.io/badge/privacy-no%20tracking%20%C2%B7%20no%20ads-558B2F)

</div>

---

## Screenshots

<div align="center">
<table>
  <tr>
    <td align="center"><img src="docs/screenshots/home.png" width="200" alt="Home dashboard" /><br /><sub><b>Home</b><br />Your hunt at a glance</sub></td>
    <td align="center"><img src="docs/screenshots/discover.png" width="200" alt="Discover books" /><br /><sub><b>Discover</b><br />Search Open Library, add in one tap</sub></td>
    <td align="center"><img src="docs/screenshots/trending.png" width="200" alt="Trending" /><br /><sub><b>Trending</b><br />Today's most-opened books</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/trending-shelves.png" width="200" alt="Genre and mood shelves" /><br /><sub><b>Browse shelves</b><br />Store-style genre and mood rows</sub></td>
    <td align="center"><img src="docs/screenshots/wishlist.png" width="200" alt="Wishlist" /><br /><sub><b>Wishlist</b><br />Track what you're still looking for</sub></td>
    <td align="center"><img src="docs/screenshots/details.png" width="200" alt="Book details" /><br /><sub><b>Book details</b><br />Descriptions, ratings, editions, links</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/found.png" width="200" alt="Found books" /><br /><sub><b>Found books</b><br />Everything you've spotted, with covers</sub></td>
    <td align="center"><img src="docs/screenshots/scan.png" width="200" alt="Live scanner" /><br /><sub><b>Scan</b><br />Point at a shelf, matches light up</sub></td>
    <td align="center"><img src="docs/screenshots/settings.png" width="200" alt="Settings" /><br /><sub><b>Settings</b><br />Theme, scan speed, sensitivity, credits</sub></td>
  </tr>
</table>
</div>

## Why ShelfScout?

Bookshop shelves are dense, spines are tiny and printed sideways, and nobody remembers their whole to-read list. ShelfScout keeps the list on your phone and does the looking for you: aim the camera along a shelf and any wishlist book that appears is highlighted in real time.

## Features

- **Live scan:** CameraX analyses the viewfinder continuously and draws a highlight over every wishlist book it recognises, with a haptic buzz when a new one is spotted.
- **Photo scan:** take or pick a photo of a shelf and get every match marked on the image.
- **Three ways to recognise a book,** combined for accuracy:
  - **Barcode:** reads the ISBN barcode (EAN-13) for the most reliable match.
  - **Cover matching:** ORB feature matching with a RANSAC homography confirms a saved cover really appears in frame, at any size, angle or rotation.
  - **Title and author text:** on-device OCR reads covers and spines, including sideways text, with fuzzy matching that tolerates glare and partial words.
- **Discover:** search Open Library by title, author, ISBN or publisher and add books to your wishlist in one tap. Covers download in the background.
- **Wishlist:** search, filter by status (Wishlist, Looking, Found, Purchased), add notes such as edition or price, and mark books as found.
- **Found books:** every strong match is recorded so you keep a history of what you've spotted.
- **Collapsible results sheet:** hide or show the list of matches so it never blocks the camera view.
- **Light and dark themes** with a Material 3 design.

## Privacy

ShelfScout is built to keep your data on your device.

- No account, backend, analytics, ads or crash reporting.
- Scanning (OCR, barcode, cover matching) runs fully on-device with bundled models, so it works without a connection.
- Camera frames and photos are never uploaded.
- The only network traffic is Open Library searches and the cover images of books you choose to add.

## How recognition works

```
Camera frame / photo
        │
        ├── Barcode scanner (ML Kit) ──────────► ISBN match        ─┐
        ├── Cover matcher (OpenCV ORB + RANSAC) ─► cover match      ─┼─► merge per book ─► confidence ─► highlight boxes
        └── Text recogniser (ML Kit, 3 orientations) ► title/author ─┘
```

The three recognisers run **concurrently**. Results are merged per book: the most confident method wins, and agreement between methods raises the score. A match is **Strong** at 80% or above and **Possible** from 55%. Anything lower is hidden.

## Tech stack

| Area | Choice |
| --- | --- |
| Language / UI | Kotlin, Jetpack Compose, Material 3 |
| Architecture | MVVM with repositories and a lightweight service locator |
| Local data | Room (SQLite), DataStore preferences |
| Networking | Retrofit with kotlinx.serialization, Open Library API |
| Camera | CameraX (preview and image analysis) |
| Recognition | ML Kit text recognition and barcode scanning (bundled models), OpenCV |
| Images | Coil, with covers cached in app-private storage |
| Background | WorkManager |

## Project structure

```
ShelfScout/
├── app/           UI (Compose screens, ViewModels), data layer (Room, repositories, Open Library), DI
└── recognition/   UI-independent recognition engine: OCR, barcode, cover matching, scoring, pipeline
```

## Getting started

**Requirements:** Android Studio with a recent Android SDK (compile and target SDK 36), JDK 17+, and a device or emulator running Android 7.0 (API 24) or newer. A physical device is recommended for camera scanning.

1. Clone the repository and open the folder in Android Studio.
2. Make sure `local.properties` points to your SDK:
   ```properties
   sdk.dir=<path to your Android SDK>
   ```
3. Let Gradle sync, then run the `app` configuration on your device.
4. Grant the **Camera** permission the first time you open the Scan tab.

From the command line:

```bash
./gradlew :app:installDebug      # debug build
./gradlew :app:installRelease    # optimised build, best for judging scan speed
```

> **Tip:** debug builds of Compose apps are noticeably slower than release builds. Use a release build when judging performance.

## Roadmap

- [ ] Release signing and code shrinking (R8) with tested keep rules
- [ ] Local backup and restore
- [ ] Scanner performance settings

---

<div align="center">
<sub>Built with Kotlin and Jetpack Compose. Book data and covers courtesy of <a href="https://openlibrary.org">Open Library</a>.</sub>
</div>

## Credits

- **Special thanks to [Erpli.com](https://erpli.com): powered by Erpli.**
- Book data and covers: [Open Library](https://openlibrary.org), an Internet Archive project.
- Extra descriptions: Google Books.
- On-device recognition: Google ML Kit.

## Found a bug?

Please [report it on GitHub](https://github.com/trilokmehta/ShelfScout/issues/new). Include your Android version, what you were doing and, if you can, a screenshot.
