<p align="center">
  <img src="docs/brand/icon.svg" width="96" alt="">
</p>

<h1 align="center">TTSing</h1>

<p align="center">
  Reads your EPUBs, PDFs and news aloud, highlighting every word as it's spoken.
</p>

<p align="center">
  <a href="https://github.com/PedroLFerraz/TTSing/releases/latest"><img src="https://img.shields.io/badge/download-APK-FFD400?labelColor=111111" alt="Download the APK"></a>
  <img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84" alt="Android 8.0+">
  <img src="https://img.shields.io/badge/Linux-desktop-FCC624" alt="Linux desktop">
  <img src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF" alt="Kotlin and Jetpack Compose">
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-MIT-lightgrey" alt="MIT license"></a>
</p>


An Android app (Kotlin + Jetpack Compose) that reads your EPUB and PDF library aloud with
text-to-speech, highlighting the current sentence and word karaoke-style and
auto-scrolling to follow along. Built for Portuguese and English books, with
background playback and media-notification controls. A Linux desktop app does the same for
the books on your PC: see [On Linux](#on-linux).

![TTSing: the library, the reader mid-sentence, a PDF being read, the reading settings sheet, and the news list](docs/screenshots/showcase.png)

![The settings sheet with the sleep timer, the app's own neural voices with their downloads, and the reader with the speed chip in the footer](docs/screenshots/neural-voices.png)

## Look

Black surfaces, and one yellow — `#FFD400` — reserved for whatever is live: the sentence
being spoken, the word inside it, how far through a book you are, unread stories, and the
play button. Nothing else is allowed to use it. Metadata is uppercase JetBrains Mono, the
interface is Space Grotesk, and the page itself is Source Serif 4; all three are bundled as
font resources, so a reader with no network still looks right. The screenshots above are the
app running, not mockups.

## Features

- **Library** — pick any folder of `.epub` and `.pdf` files (Storage Access Framework);
  covers, titles, authors and reading progress are cached so the list opens instantly.
  Progress is measured in characters, so a book full of tiny cover and title-page items
  doesn't look further along than it is.
- **Reader** — native Compose rendering of chapters (headings, paragraphs, quotes,
  inline images) laid out as **swipeable pages** (left/right), like a real e-reader, with
  a table-of-contents drawer, adjustable font size, and black / light / sepia / system
  themes — black by default, since the app around the page is black whatever the system says.
  The book reads as **one continuous run of pages**: the last page of a chapter is followed
  straight by the first page of the next, in both directions, and blank spine items are
  skipped. Chapters stay as navigation — the contents drawer, « », and ticks on the progress
  bar — never as a wall while reading.
- **KOReader-style footer** — the page of the *whole book* (`PAGE 60 / 2571`) and its
  percentage, the clock, a progress bar across the book with a tick at each chapter start,
  then the time left in the chapter and in the book. Page counts come from paginating every
  chapter exactly as the pager does, in the background, and are cached per screen size and
  font size; the font slider moves in 5% steps so each size is one cached layout.
- **Read-aloud TTS** — Android `TextToSpeech`, one utterance per sentence, with the next
  sentence synthesized while the current one plays. Synthesis and speech take about the same
  time for a neural voice, so doing them in turn put a silence before every sentence — worse
  the faster you read, since the audio gets shorter while the synthesis does not. The sentence being read turns yellow and the exact
  word inverts to black-on-yellow (`onRangeStart` word callbacks). Pages turn automatically
  to keep up with the voice. Sentences end where sentences end: not after "Dr.", "Sra.",
  "pág.", an initial ("W. H. Auden") or a Roman numeral ("Livro IV."), while real one-word
  sentences ("Não.") are kept — and heard, however short they are.
- **Language picker** — books often declare the wrong `dc:language` (or none), which used to
  mean a German book read aloud in English with no way to fix it. The reader's settings sheet
  now lets you pick the reading language first, from the languages your TTS engine actually
  has voices for; the voice list below then follows that choice. The override is remembered
  **per book**, and the chosen voice is remembered **per language**.
- **Voice picker** — in the reader's settings sheet, voices are grouped by region
  (US / GB / …), the currently-speaking voice is marked, each shows quality and
  offline/online, and a "Device default" option returns to the engine's built-in voice.
  Whichever you pick — "Device default" included — stays until you pick another; a book
  starts on the device's voice until you do, since those hold up best at high speeds.
  Speed goes up to **2.5×**.
- **The app's own neural voices** — above the device's voices sits "in this app · neural":
  Piper voices (MIT) run locally by sherpa-onnx, no network and no second app. One ships
  inside the APK (**pt-BR Faber**), so a Brazilian book can read well out of the box; the others
  download from that same list with a progress bar, and a long press deletes one to get the
  space back. A voice downloads 67 MB and keeps 60 MB: they share one copy of espeak-ng's
  phoneme data instead of carrying 20 MB of it each. Speed is applied by the *model* (`length_scale`), so 2.5× is genuinely
  faster speech, not a pitched-up recording.
  Which voices are listed was decided by measurement — real-time factor is synthesis seconds
  per second of speech, measured with the same sherpa-onnx the app uses:

  | voice | size | RTF |
  | --- | --- | --- |
  | Piper *medium* (pt-BR faber/cadu/jeff, en lessac/hfc/amy) | 63 MB | 0.04 – 0.055 |
  | Piper *high* (en_US ryan) | 121 MB | 0.22 |
  | Piper medium, int8 dynamic quantization | 19 MB | 0.49 |

  So the catalogue lists medium voices: "high" is five times heavier and is what makes a
  phone fall behind and leave gaps between sentences, and int8 quantization turned out to be
  a dead end for VITS — twelve times *slower* than fp32 for a third of the size.
  `gradlew fetchPiperVoices` fetches the bundled model; it is not in git, and a build without
  it simply offers no built-in voice.
- **Time to finish** — worked out the way KOReader does it: pages left × this book's seconds
  per page. The pace is learned from listening to *this* book (normalised to rate 1.0 and
  saved with it), starting from the voice's measured speed until there's enough of the book
  to go on. It's to the minute, and the book's total is the chapter's time plus a fixed figure
  for the chapters after it, so each minute off the chapter is exactly one minute off the book.
  The pace is taken afresh at each chapter, never mid-chapter, so the figures don't wander.
- **Footnotes in a popup** — a note leaves the flow of the text; its call-out stays on the
  page as a small `¹` or `*`, and tapping it opens the note in a panel along the foot of the
  page, the way KOReader does. The voice reads past both. Linked notes (`epub:type="noteref"`,
  or a bare number linking to the note, in the chapter or in a separate notes file) are
  followed to their text; notes a converter gathered after the last part of a split chapter
  leave the flow there too, rather than being read out as stray paragraphs. A converted print book's unlinked notes — an asterisk after a word,
  and a paragraph starting `* ` wherever the printed page ended — are matched to their
  asterisks, and the sentence the page break cut in two is joined back together; a note that
  can't be matched stays where it was.
- **Messy-EPUB clean-up** — footnote call-outs that lead nowhere and page-break markers are
  stripped before rendering, so the voice doesn't read "palavra um" for a footnote number;
  an ordinal's raised letter ("1<sup>a</sup> edição") becomes "1ª", not a call-out to drop.
  Conservative by design: a well-formed book is left untouched.
  Two more real-world defects are worked around: chapters whose bytes are UTF-8 but whose
  `<meta>` claims `iso-8859-1` (obeying the declaration turns every `’` into `â€™`, on screen
  *and* in the voice), and `linear="no"` spine items, which are skipped so a book doesn't
  open on a blank cover page.
- **PDFs** — read as reflowed text rather than page images, so font size, themes,
  tap-to-read and the highlighting all work as they do for an EPUB. Running headers and page
  numbers are dropped, lines are joined back into paragraphs, words hyphenated across a line
  break are mended, a sentence cut by a page or column break is rejoined, and larger type
  becomes headings. **Pictures come along too**, placed between paragraphs: each one is drawn
  from its own rectangle of the page by the platform renderer, so it looks exactly as it does
  in the PDF, and a picture that sits in the middle of a paragraph waits for that paragraph to
  end rather than splitting a sentence. Bullets, rules, small icons and page backgrounds are
  left out; a cover picture is kept. Figure captions stand as their own line, footnotes are
  read after the paragraph that cites them (their numbers taken out of the text), and
  typeset hyphens are mended like ordinary ones. Sections follow the PDF's bookmarks —
  chapters inside parts, not whole parts — or runs of ten pages when it has none. The
  cover is the first page, rendered. Scanned PDFs with no text layer say so rather than
  showing empty pages (there is no OCR).
- **Tap to start** — tap any paragraph to begin reading from there (from the sentence you
  actually touched, not the top of the page).
- **Speed in steps** — 0.5× to 2.5×, chosen from a list rather than dragged on a slider:
  every change re-speaks the sentence, so a slider restarted the reading at every hair of
  movement. A chip beside the clock steps through the same values without opening the sheet.
- **Sleep timer** — 15, 30 or 60 minutes, or "until this chapter ends". The footer counts it
  down, and the reading stops where it is, so falling asleep doesn't lose your place.
- **News feeds** — the RSS icon in the library opens straight onto the latest stories across
  every subscribed feed (not a feed picker first); "Manage feeds" from there is where you add
  or remove subscriptions. Reads a story the same way as a book. Articles are fetched and
  stripped down to the actual text (navigation, cookie banners, related-story rails and
  newsletter prompts are scored out), so the **whole** piece is read aloud rather than the
  truncated summary the feed ships. Feeds that inline their full text are used directly, and
  if a page can't be reached the reader falls back to the summary and says so. Photos and
  their captions are kept, downloaded once and cached on disk; lazy-loaded sources (`data-src`,
  `srcset`) are resolved, and tracking pixels, SVG icons and placeholder data URIs are filtered
  out. The article list itself shows a thumbnail per story — pulled from the feed's own media
  metadata (`media:thumbnail`, an image `enclosure`) where it offers one, or backfilled from
  the article's own lead photo the first time it's opened. Each feed can be filtered by words
  in its titles ("only show titles with", "hide titles with"; case and accents don't matter),
  so a channel can show just the one series you follow. A YouTube channel is read through the
  separate lists YouTube keeps of its videos, Shorts and live streams, so each can be shown or
  hidden, and Shorts don't push videos out of the 15 uploads a feed carries.
- **Anki flashcards** — long-press a sentence, tap the word you didn't know, type what it
  means, and the card goes straight into AnkiDroid. The front is the sentence with the word
  in bold plus the sentence spoken by the book's own voice; the back is your definition.
  Cards land in a `TTSing` deck, tagged with the book.
- **Background playback** — a foreground media service keeps playing with the screen off,
  with play/pause and ±sentence controls in the notification and on the lock screen.
- **Screen stays on in the app** — while TTSing is in front the screen never dims or locks,
  so the page you're reading along with stays put; leave the app and the phone sleeps as usual.
- **Any language your engine speaks** — the reading language starts from the EPUB's
  `dc:language` and can be overridden per book (see above). Speed and pitch are global;
  the voice is saved per language.


## Install

Download `TTSing.apk` from the [latest release](https://github.com/PedroLFerraz/TTSing/releases/latest),
open it on the phone and allow the install from that source. It needs Android 8.0 or newer. To build
it yourself, see below.

## On Linux

The desktop app is the library and the reader with the same voices: your books folder as a
file explorer (its subfolders down the side, covers or a list beside them, search across all of
it), and the paged reader with the karaoke highlight, contents, footnote popups, black / light /
sepia pages, the time left and a sleep timer. A PDF opens as its own pages, with the sentence
being read marked on the page as on the phone; it can be switched to reflowed text per book. Moving, renaming and trashing a book does it to the file; reading
positions follow. News, video and flashcards are Android only for now, and the phone and the PC
keep separate places in a book.

```sh
desktop/install-linux.sh      # builds it and installs it for you: no root, its own Java runtime
ttsing                        # or TTSing from the app launcher; it also opens .epub and .pdf files
```

Building needs JDK 17; the rest downloads on the first build. Voices are fetched from the reader's
settings panel (about 67 MB each, kept in `~/.local/share/ttsing/voices`), the same Piper voices as
on the phone, run by the same sherpa-onnx. Faster than 1.5× is played faster with the pitch kept,
as on Android. The library index, positions and settings live in `~/.local/share/ttsing`;
`desktop/uninstall-linux.sh` removes the app and leaves them.

| Key | |
| --- | --- |
| → ← PgDn PgUp, the wheel, a click in the margin | turn the page (two side by side in a wide window) |
| Space | read aloud / pause |
| ↓ ↑ | next / previous sentence |
| double-click | read from that sentence |
| Ctrl + / Ctrl − | type size |
| Esc | close a panel, then back to the library |

`./gradlew :desktop:run` runs it from the source tree.

## Requirements

- JDK 17 and the Android SDK (platform 36, build-tools 35.0.0, platform-tools). Android Studio
  is optional.
- A device or emulator running Android 8.0 (API 26) or newer, with a TTS engine and the
  Portuguese/English voice data installed (Settings → System → Languages →
  Text-to-speech). **Note:** stock emulator images often ship English only — for
  Portuguese, test on a physical phone or install the pt voice via Google TTS.
- For the flashcard feature: [AnkiDroid](https://play.google.com/store/apps/details?id=com.ichi2.anki)
  installed on the same device. The first card asks for AnkiDroid's
  `READ_WRITE_DATABASE` permission. Without AnkiDroid the rest of the app works
  normally — adding a card just reports that it isn't installed. The API comes from
  JitPack (`com.github.ankidroid:Anki-Android:api-v1.1.0`), so the first sync needs
  network access.

## Build & run

From a terminal on Linux:

```sh
echo "sdk.dir=$HOME/Android/Sdk" > local.properties
./gradlew :app:fetchPiperVoices    # once: the bundled pt-BR voice, not kept in git
./gradlew :app:assembleDebug       # → app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:testDebugUnitTest   # the JVM unit tests
```

`./build-apk.sh` builds the signed release APK and copies it to `TTSing.apk` in the project
folder, ready for `adb install -r TTSing.apk`. It signs with the key named in
`keystore.properties` (gitignored, holding `storeFile`, `storePassword`, `keyAlias` and
`keyPassword`). Android installs an update only if it's signed with the same key as the
installed app, so keep that keystore safe. Replacing the app any other way means uninstalling
it, and that loses its reading positions and settings.

## Trying it out

Sample books are in `sample-books/` (`the-little-garden.epub` in English and
`o-pequeno-jardim.epub` in Portuguese). Copy them onto the device/emulator (e.g. into
`Download/`), then in the app tap the folder icon and choose that folder. Open a book and
press play to see the sentence/word highlighting and auto-scroll.

## Architecture

Three Gradle modules. **`core/`** is plain Kotlin/JVM and holds everything that needs no
Android: EPUB parsing, PDF reflow, sentences and words, reading positions and page arithmetic,
voice choice, timing and voice downloads. **`app/`** is the Android app built on it, and
**`desktop/`** the Linux app (Compose Multiplatform). Packages keep the same names across them,
so the map below covers `core/` and `app/` together.

The two PDF files that only need PDFBox, `PdfBook.kt` and `PdfExtract.kt`, live in `app/`
against PDFBox-Android; the desktop build compiles the same files against Apache PDFBox, whose
API is the same under another package name. The fonts and the icon are shared the same way.

```
data/book/    BookDocument — an open book of either format: sections of blocks, a TOC,
              images. EpubDocument wraps the EPUB parser; everything downstream uses this.
data/epub/    EpubParser (ZIP + OPF + nav/NCX), ChapterLoader (XHTML → blocks via Jsoup),
              BreakIterator sentence segmentation. Pure JVM, unit-tested.
data/pdf/     PdfDocument (PDFBox-Android: positioned lines, bookmarks, metadata; first-page
              cover and figures drawn via PdfRenderer), PdfReflow (lines → paragraphs and
              headings, figures placed between them, headers and page numbers dropped —
              pure JVM, unit-tested), PdfMetadata.
data/db/      Room cache of book metadata, reading position and per-layout page counts.
              Migrated, not dropped, on schema changes — reading positions live here.
data/news/    RssParser (RSS 2.0 + Atom), ArticleExtractor (readability-style scoring to pull
              the article body out of a news page), HttpFetcher, NewsRepository. Its own Room
              database (`ttsing-news.db`) with real migrations — feed subscriptions are user
              data, unlike the books cache.
data/settings DataStore: folder URI, speed, pitch, font size, theme, voice per language
              (`voice_<lang>`), language override per book (`booklang_<id>`).
data/         BookRepository — SAF folder scan, cover extraction, position persistence.
tts/          SpeakingSpeed (measured chars/second, ratio of sums, per voice),
              SpeechEngine (sentence queue + word callbacks), BookContentSource
              (sentence stream across block/chapter boundaries), ReadingService
              (foreground media service, MediaSession, notification, audio focus),
              ReadingController (binds the UI to the service).
anki/         CardDraft (sentence + target word → Anki HTML), CardAudio (its own
              TextToSpeech for synthesizeToFile, so playback is never interrupted),
              AnkiExporter (AnkiDroid AddContentApi: deck, note type, media, note).
ui/library    Folder picker + cover grid.
ui/reader     Continuous pager over a window of chapters, karaoke highlight, whole-book
              page counts (BookPages), the footer, TOC, settings sheet, flashcard sheet.
```

A reading position is `(chapterIndex, blockIndex, sentenceIndex)`; TTS utterance IDs encode
it, so every speech callback maps directly to what to highlight and where to scroll.

## Tests

Pure-JVM unit tests under `core/src/test`, `app/src/test` and `desktop/src/test` cover EPUB parsing (EPUB 2 NCX + EPUB 3 nav,
percent-encoded hrefs, cover detection), the XHTML→blocks conversion, Portuguese/English
sentence segmentation, end-to-end parsing of the real sample EPUBs, PDF reflow (headers
and page numbers, de-hyphenation, paragraph and page breaks, headings, where figures go
and which pictures are decoration), whole-book page
arithmetic, and the speaking-speed estimate — including a replay of sentences logged on a
device, against the old average and the new one; and on the desktop, the library's file
operations and the pitch-kept speed-up. `app/src/test` also runs composables and the news
database on the JVM with Robolectric (pinned to SDK 34 in `robolectric.properties`, since newer
SDKs need Java 21): the reader's contents drawer, and the news DAO on an in-memory Room
database. Run with
`./gradlew :core:test :app:testDebugUnitTest :desktop:test`;
CI runs them on every push (`.github/workflows/ci.yml`).

## License

TTSing's own code is MIT; see [LICENSE](LICENSE). The APK also carries:

- [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) (Apache-2.0), which runs the neural voices;
- the [Piper](https://github.com/rhasspy/piper) voice pt-BR Faber, under the license in its model card,
  and [espeak-ng](https://github.com/espeak-ng/espeak-ng)'s phoneme data (GPL-3.0), unmodified;
- [PDFBox-Android](https://github.com/TomRoush/PdfBox-Android) and Apache Commons Compress (Apache-2.0),
  [jsoup](https://jsoup.org/) (MIT), the [AnkiDroid API](https://github.com/ankidroid/Anki-Android/tree/main/api)
  (LGPL-3.0), and AndroidX and Kotlin coroutines (Apache-2.0);
- the fonts JetBrains Mono, Space Grotesk and Source Serif 4 (SIL Open Font License 1.1).

The Linux app carries sherpa-onnx, jsoup, Commons Compress and the fonts as above, and
[Apache PDFBox](https://pdfbox.apache.org/) with its JBIG2 decoder, Compose Multiplatform and
kotlinx.serialization (Apache-2.0), and [jai-imageio-jpeg2000](https://github.com/jai-imageio/jai-imageio-jpeg2000)
(BSD-3-Clause and the JJ2000 license), which draws scanned PDFs' JPEG 2000 pages; its voices are
downloaded, not bundled.
