# Night Reader — Android PDF reader

**Read after dark, without distractions.**

Night Reader is a native, open-source Android PDF reader designed for comfortable nighttime reading. It combines full colour inversion, adaptive dark themes, a minimal reading interface, and locally stored reading tools. The application does not require an account or an internet connection.

[![Version](https://img.shields.io/badge/version-0.3.1--preview-7063B8)](downloads/Night_Reader.apk)
[![Android](https://img.shields.io/badge/android-15%2B-3DDC84)](#requirements)
[![License](https://img.shields.io/badge/license-Apache%202.0-blue)](LICENSE)
[![Privacy](https://img.shields.io/badge/privacy-offline-2E7D32)](#privacy)

## Download

[![Download Night Reader APK](https://img.shields.io/badge/Download%20Night%20Reader%20APK-2E7D32?style=for-the-badge&logo=android&logoColor=white)](https://github.com/Venkata-Suresh-Babu/Night-reader-android-application/raw/refs/heads/main/downloads/Night_Reader.apk)

[Direct APK link](https://github.com/Venkata-Suresh-Babu/Night-reader-android-application/raw/refs/heads/main/downloads/Night_Reader.apk) · Android 15+

The direct download above works in mobile browsers and points to the latest signed APK, named `Night_Reader.apk`. This is a development preview for **Android 15 (API 35) or newer**, not a Google Play release. The installed app and launcher icon are named **Night Reader**, with the build version tracked separately (currently 0.3.1-preview). Verify the file against [SHA-256 checksums](downloads/SHA256SUMS) if desired.

1. On your Android phone, tap the direct APK link above. If the GitHub mobile app opens a file preview instead, open the link in Chrome or another browser and download the APK.
2. Open the file. If Android prompts for permission to install from this source, review the prompt and allow it only for the app you used to download the file.
3. Open Night Reader, select **Open PDF**, and choose a local document.
4. Tap the PDF to reveal or hide reading controls. Use the overflow menu for appearance and reading tools.

The provided APK shares the package ID and development signing certificate of the previously distributed v0.2 and v0.3 previews, and has a higher version code. Install it over those builds without uninstalling them so the local library is retained. The earlier v0.1 preview used a different package ID and remains separate.

Previous build: [v0.3.0 preview](downloads/Night_Reader_v0.3.0_preview.apk).

## Interface previews

<table>
  <tr>
    <td align="center"><img alt="Library UI preview" src="docs/screenshots/library.png" width="240"/><br/><b>Document library</b></td>
    <td align="center"><img alt="PDF reader in Invert mode UI preview" src="docs/screenshots/invert-reader.png" width="240"/><br/><b>Invert reading mode</b></td>
    <td align="center"><img alt="Reading menu UI preview" src="docs/screenshots/reading-menu.png" width="240"/><br/><b>Reading menu</b></td>
  </tr>
</table>

*Illustrative interface previews reconstructed from the v0.3 layout and the app's original demo PDF, not screenshots captured on a physical device. No personal documents are shown.*

## Features

| Area | Available in v0.3.1 |
| --- | --- |
| Reading themes | Invert, Intelligent, AMOLED, Slate, Sepia and Original |
| Intelligent dark mode | Adapts neutral paper and text while attempting to retain original image and diagram colours |
| Full inversion | Exact RGB colour negative, including images |
| Navigation | Page jump, previous/next, page scrubber, remembered reading position |
| Reading layouts | Vertical continuous scrolling and horizontal page swipe |
| Zoom | Pinch and double-tap in single-page mode, fit-to-width, fit whole page, zoom controls |
| Annotation | Drag-to-highlight in four colours, bookmark pages, undo and review saved highlights |
| Search | Search selectable PDF text and navigate highlighted matches |
| Reader controls | Compact menu, bottom sheets and full-screen reading |
| Reading assistance | Extract text, offline text-to-speech using an installed voice, starter English/Hindi/Telugu glossary |
| Export | Export a flattened annotated PDF copy; rotate, extract or remove a page in a separate copy |
| Library | Import private PDF copies, rename local entries, resume reading |

### How the themes differ

- **Invert** is the default and maps every RGB pixel to its negative. It is predictable and improves the contrast of typical black-on-white books, but changes photo colours.
- **Intelligent**, **AMOLED**, and **Slate** use text bounds and a heuristic for image regions to adapt paper and text contrast while attempting to preserve artwork. Colour preservation is best-effort rather than guaranteed, especially for scans, complex charts and flattened page content.
- **Sepia** offers a warm-paper alternative. **Original** keeps the PDF's original colours.

## Privacy

Night Reader is designed to work offline, with **no INTERNET permission**, accounts, advertising, tracking, analytics or cloud synchronization. Imported documents, bookmarks, reading progress and highlights are stored locally in app-private storage. File import and export use Android's system document picker. No remote text recognition or translation service is used.

Uninstalling the app removes its app-private library. Keep your original PDFs and export any annotated copies you want to retain. Exported copies are rasterized and do not preserve the original PDF text layer or editable annotations.

## Requirements

- Android 15 or newer (minimum SDK 35).
- Available local storage for imported documents.
- For read-aloud, an installed offline Android text-to-speech voice.

## Build from source

**Development environment:** Android Studio with Android SDK Platform 35, Android Gradle Plugin 8.7.3, Gradle 8.10.2 (wrapper included), and JDK 17 or later.

```bash
git clone https://github.com/Venkata-Suresh-Babu/Night-reader-android-application.git
cd Night-reader-android-application
./gradlew :app:assembleDebug
```

On Windows, use `gradlew.bat :app:assembleDebug`. Configure the Android SDK location in Android Studio or your local environment before building. Initial Gradle dependency setup may require network access; the installed application itself works offline.

The debug APK is produced at `app/build/outputs/apk/debug/app-debug.apk`. Local builds use your own debug signing key. The distributed preview's private signing key is intentionally **not** included.

### Rendering tests

The rendering policy tests run without an Android device:

```bash
mkdir -p build/rendering-tests
javac -d build/rendering-tests \
  app/src/main/java/org/nightreader/app/ThemeMath.java \
  app/src/main/java/org/nightreader/app/TilePolicy.java \
  tests/RenderingTest.java
java -cp build/rendering-tests org.nightreader.app.RenderingTest
```

The supplied build passed 18 rendering-policy assertions. APK signature and package metadata were also verified. Physical-device testing of the revised UI remains outstanding.

## Project architecture

```text
app/src/main/
  java/org/nightreader/app/
    MainActivity.java       Library, reading UI, navigation and menus
    ReaderPage.java         PDF display, gestures and highlights
    PdfEngine.java          Android PDF rendering and text extraction
    SmartTheme.java         Bitmap transformation and image masks
    ThemeMath.java          Pixel-level colour mapping
    TilePolicy.java         Image-region classification
    LibraryStore.java       Local document and annotation state
    GlyphView.java          Custom line icons
    DemoPdf.java            Original demo document
    OfflineWords.java       Starter offline glossary
  res/                      Application visuals and theme
tests/                      Rendering-policy checks
downloads/                  Installable preview APK and checksum
docs/screenshots/           Labeled illustrative UI previews
```

The core is written in Java and uses Android's native PDF renderer rather than remote services or a web-based reader.

## Known limitations and roadmap

Night Reader is a preview, not a production-complete PDF editor. Scanned PDFs can be opened and viewed, but **offline OCR is not implemented**. Search and text extraction work only on existing, selectable text. Image preservation is heuristic; exported annotations are flattened into a copy, while bookmarks are stored privately. The glossary is intentionally limited rather than a full translation engine. Some encrypted or unsupported PDFs may not open.

Planned areas of work:

- Offline OCR for scanned pages, with searchable recognized text.
- More reliable colour preservation for charts, photographs and scanned content.
- Editable native PDF annotation persistence and export.
- Accessibility, performance and device-compatibility testing.
- Continued interface refinement, with feedback from Android users.

## Contributing

Bug reports, feature suggestions and pull requests are welcome.

1. Open an [issue](https://github.com/Venkata-Suresh-Babu/Night-reader-android-application/issues) with the Android version, steps to reproduce, expected behaviour and actual behaviour.
2. Fork the repository, create a focused branch, and submit a pull request.
3. Run the rendering tests and explain any manual testing. Do not attach confidential PDFs, exposed credentials or private signing keys.

## License

Night Reader is distributed under the [Apache License 2.0](LICENSE). See the license for terms governing use, modification and distribution.
