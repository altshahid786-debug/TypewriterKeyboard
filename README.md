# Typewriter Keyboard (Android APK)

A real system-wide Android `InputMethodService` mechanical typewriter keyboard — **hardware-accelerated with offscreen bitmap deck caching**, **true ergonomic landscape mode with Android 15 edge-to-edge & cutout insets**, a **Tools Hub control center** (Cursor D-Pad, Calculator, NumPad, Quick Snippets, Unicode Symbols, Fancy Fonts, One-Handed Mode, Split Landscape, Top Number Row, Incognito Mode), **5 synthesized mechanical switch sound packs**, **Glide / Swipe-to-Type**, **Spacebar Trackpad Cursor Scrubbing**, **Backspace Swipe-Delete-Word**, **18 universal layouts & scripts**, **118,890-word offline dictionaries**, **1,064 unique emojis**, **built-in live GIPHY search + 12 offline animated GIF stickers**, **whisper-tuned continuous Voice Dictation**, **36-language live translation + Auto-Detect**, and **26 color themes + 12 backspace accents**.

## Download APK
Grab the ready-to-install APK from the **[Releases](https://github.com/altshahid786-debug/TypewriterKeyboard/releases)** tab (`TypewriterKeyboard-v2.0.1.apk`), or download the latest build from **Actions → Build Android APK**.

## What's Fixed in v2.0.1 (Zero-Lag Typing, SHARK² Glide & Multi-Touch Fixes)
- **Eliminated Typing Lag**:
  - Offloaded prefix + Damerau-Levenshtein dictionary lookups off the main UI thread (`tw-predict` executor with stale-token guard so Space never applies an old autocorrect while still doing instant O(1) contraction/typo fixes).
  - Eliminated `HashSet<Integer>` boxing, `adjacentKeys()` allocations, repeated non-English `LangIndex` rebuilds, and per-word `float[][]` allocations in `PredictionEngine` (thread-local DP scratch buffer + disjoint-bucket bitmask + capped scans).
  - **Lazy Drawer Refreshes**: `applyAllThemes()` now only updates the **currently visible** drawer instead of rebuilding all 14 hidden drawers (hundreds of Views) on every text-box tap, rotation, or theme switch. Deferred `GifDrawerView` network fetch until the GIF drawer is actually opened.
  - **Zero Main-Thread Haptic Stalls**: `Haptics.java` now caches `Vibrator`, capabilities (`areEffectsSupported`), attributes, and prebuilt `VibrationEffect`s once, dispatching IPCs on a dedicated `tw-haptic` thread.
  - **Zero Full-Bitmap Rebuilds on Capital Letters**: `TypewriterKeyView` caches all hot prefs/locale in fields, skips gradient shaders on brief pressed-key draws, uses primitive `float[256]` glide arrays (zero `PointF` GC churn), and renders the `Shift` active state as a tiny dynamic overlay so typing `H → e → l → l → o` never rebuilds `baseBitmap`.
- **Upgraded Glide / Swipe-to-Type (SHARK² Geometric Path Matcher)**:
  - Replaced raw key-hit string matching with arc-length-resampled (`N=20`) **geometric polyline matching** against live key-center coordinates — tolerating messy curves, neighbor pass-throughs, slightly off-center starts/ends, and double letters (`hello`, `good`, `beautiful`, `morning`).
  - Raised glide activation threshold (`max(34dp, 0.80×keyW)`) and downsampled instead of dropping the start of long words (`256`-point buffer). Short accidental slips fall back to a normal keypress instead of eating your tap!
- **Typing & Multi-Touch Fixes**:
  - True **Shift chording** (hold `Shift` + tap letter for uppercase without toggling Caps).
  - **Spacebar cursor deadzone (`22dp`)** before scrubbing (`12dp`/char) so thumb rolls while tapping Space never jump the cursor instead of inserting a space.
  - **Deliberate Backspace swipe-delete-word (`44dp` initial / `42dp` step)**, non-blocking multi-touch `ACTION_MOVE`, fast roll-over glide cancellation, tighter edge snapping (`16dp × 14dp`, excluding One-Handed rail), and `hasSelection` / URL-safe suggestion taps.

## What's New in v2.0.0 (Speed, Landscape Overhaul & Complete Pro Toolkit)
- **Hardware-Accelerated Offscreen Bitmap Deck Cache**: Replaced CPU software rendering (`LAYER_TYPE_SOFTWARE`) and per-frame gradient/shadow rebuilds with a cached `baseBitmap` static deck — each tap redraws only the active keycap, pop-up preview, or glide ribbon trail (dramatically faster frame times; auto-recycled on detach).
- **Complete Landscape & Android 15 Edge-to-Edge Overhaul**:
  - Full-width rounded-pill mechanical keys in landscape (no tiny circular keys stranded in the middle of wide screens).
  - Adaptive heights: Portrait `222 / 256 / 290dp` (+`38dp` optional number row), Landscape `140 / 160 / 182dp` (+`26dp` optional number row, clamped to safe screen share).
  - Pure-SDK `WindowInsets` (`systemBars | displayCutout` on API 30+, fallback on API 24–29) pads left/right/bottom so gesture bars and landscape camera notches never overlap `Q`, `P`, Backspace, or Spacebar.
  - Suppresses Android's white fullscreen `ExtractText` box in landscape by default (opt-in toggle if desired).
  - Dynamic drawer resizing on rotation (`onConfigurationChanged`), `10`-column emoji grid, `5`-column GIF grid, `4`-column Tools Hub, and compact landscape toolbar (`36dp`) & Voice drawer.
- **Tools Hub (4-Square Toolbar Icon) — 7 Built-In Pro Drawers**:
  - **Cursor & Edit D-Pad**: Mechanical `↑ ↓ ← →`, `Home`/`End`, `Select ON/OFF`, `All`, `Cut`, `Copy`, `Paste`, `Undo`, `Redo`, `⌫ Word`, `⌫ Char`, `↵ Enter`.
  - **Inline Calculator**: Pure-Java recursive-descent evaluator (`+ − × ÷ % ^ ( )`, decimals) with live preview and one-tap **Insert Answer** or **Insert Expr = Ans**.
  - **Mechanical NumPad**: Dedicated phone/PIN/number keypad — auto-opens on number, phone, and date/time fields!
  - **Quick Snippets**: Save and insert reusable replies/macros with one tap (seeded with 6 starter templates).
  - **Unicode Symbols Palette**: 7 curated categories (`Math`, `Currency`, `Arrows`, `Shapes`, `Fractions`, `Quotes`, `Super/Sub`) including `₹ $ € £ ¥ ₿`.
  - **Fancy Unicode Fonts**: Live 8-style transformer (`Normal`, `𝐁𝐨𝐥𝐝`, `𝐼𝑡𝑎𝑙𝑖𝑐`, `𝑩𝒐𝒍𝒅 𝑰𝒕`, `𝙼𝚘𝚗𝚘`, `Ⓒⓘⓡⓒⓛⓔ`, `𝒮𝒸𝓇𝒾𝓅𝓉`, `Ｆｕｌｌ`) transforming typed keycaps and output in real time.
  - **Kaomoji & Stamps**: Cute & spooky kaomoji, vintage stamps, and brass carriage bell tester.
- **Ergonomic & Gesture Typing**:
  - **Glide / Swipe-to-Type** with glowing ribbon trail and fast dictionary subsequence prediction (plus one-tap alternate word swap in the toolbar!).
  - **Spacebar Trackpad Cursor Scrubbing** (or switchable **Language Swipe** mode) + hold Spacebar for language picker.
  - **Backspace Swipe-Left to Delete Whole Word** (`34dp` slide gesture).
  - **Optional Dedicated Top Number Row (`1–0`)**.
  - **One-Handed Mode** (`Off / Left / Right` with `80%` deck + side flip/expand rail).
  - **Optional Split Landscape Mode** (left/right thumb clusters + dual spacebars).
  - **Smart Edge Hit-Boxes** so edge keys (`Q`, `P`, `A`, `L`, `Shift`, `Backspace`) never miss.
  - **Double-Space Period** (`. ` + auto-cap), **Smart Punctuation Pull-Back** (`hello ` + `,` → `hello, `), and **Emoji Suggestion Hints** (`love` → `❤️`).
- **5 Mechanical Switch Sound Packs & Async Synthesis**:
  - Synthesized off the main thread (`tw-sfx-synth`) so the keyboard opens instantaneously: **Typewriter**, **Blue Click**, **Thock (Linear)**, **Soft (Membrane)**, and **Bell+** with **Low / Medium / High** volume levels.
- **26 Color Themes + Auto-Dark Theme Match + 12 Backspace Accents**:
  - Added **Solarized Cream**, **Matcha Dark**, **Retro Handheld**, **Amber CRT**, **Nordic Slate**, and **Royal Amethyst** to the 20 existing themes.
  - Optional **Auto-Dark Theme Match** switches between your preferred light and dark themes with Android's system night mode.
- **Smart Field Detection & Incognito Mode**:
  - **Password / PIN fields**: Automatically suppress suggestions, autocorrect, learning, double-space period, and live translation.
  - **Number / Phone / DateTime fields**: Automatically switch to the mechanical **NumPad**.
  - **Email / URL fields**: Show `@`, `.com`, `.in`, `.org`, `/` quick chips and pause forced Space autocorrect.
  - **Incognito Mode**: Pauses clipboard auto-capture and personal dictionary learning with a clear indigo toolbar indicator.
  - **Reset Personal Learned Dictionary** button in both the IME Settings drawer and companion app.

## Core Features
- **Crisp Mechanical Haptic Feedback**: Dedicated `Haptics` engine using Android 13+ `VibrationAttributes.USAGE_TOUCH`, Android 10+ hardware effects (`EFFECT_TICK` / `EFFECT_CLICK` / `EFFECT_HEAVY_CLICK`) verified via `areEffectsSupported()` with tuned ERM amplitude fallbacks, **Soft / Crisp / Heavy** feel depth, and slide ticks.
- **Built-In Live GIPHY Search & Stickers (No Key Setup)**: Live GIPHY Trending & Search works straight out of the box with zero API key setup — plus **12 offline animated 4-frame GIF89a typewriter stickers** (`Stickers` tag). Sends real GIFs via `InputConnection.commitContent()` (with automatic link fallback).
- **118,890-Word Offline Dictionaries & QWERTY-Weighted Auto-Correct**:
  - **English (`34,664` words)** merging everyday spoken frequency words, web/tech vocabulary, contractions, Indian-English & Hinglish chat terms.
  - **17 Multilingual Dictionaries**: `es`, `fr`, `de`, `pt`, `it`, `tr`, `id`, `ru`, `ar`, `bn` (`6,000` each), `hi`, `ta`, `te` (`5,500` each), `ur` (`5,000`), and `mr`, `gu`, `pa` (`891–941` each).
  - Weighted Damerau-Levenshtein scoring, zero tiny filler spam after long words, personal learned dictionary, and Unicode-safe Space autocorrect with instant Backspace undo.
- **1,064 Unique Emojis + Quick Mood Filters**: 9 categories, 6 skin tones, quick mood filters, and one-tap `GIF ▸` shortcut. *(Uses Android's native system color emoji font.)*
- **Whisper-Tuned Continuous Voice Dictation**: Dictate in any of the 18 keyboard locales (`en-IN`, `hi-IN`, `ur-PK`, `ar-SA`, etc.) with extended whisper silence windows, top-5 alternate chips, auto-restart, and live RMS VU meter. *(Raw mic preamp gain is controlled internally by Android's `SpeechRecognizer`.)*
- **18 Universal Keyboard Layouts & Scripts**: `en`, `es`, `fr` (`AZERTY`), `de` (`QWERTZ`), `pt`, `it`, `tr`, `id`, `ru` (`ЙЦУКЕН`), `hi`, `mr`, `bn`, `ta`, `gu`, `pa`, `te`, `ur` (RTL), `ar` (RTL).
- **36-Language Translation Bar + Auto-Detect**: Offline glossary + opt-in Online mode covering 36 world languages with RTL output support.
- **Clipboard Manager**: Auto-capture (paused in Incognito/password fields), pin/unpin favorites, `+ Pin Text`, delete/clear, and smart-spaced tap-to-insert.
- **Companion Setup & Test App**: 2-step **Enable → Switch** setup, live interactive preview keyboard, 18-language manager, 26-theme gallery, 12 backspace colors, Voice/Mic permission controls, and full Layout/Landscape/Pro Tools settings.

## Install on Android
1. Download `TypewriterKeyboard-v2.0.1.apk` from Releases.
2. Open the APK on your Android phone (allow *Install unknown apps* if prompted). Updates install cleanly over prior builds (same signing key).
3. Launch **Typewriter Keyboard**, tap **1. Enable Keyboard**, then **2. Switch Keyboard**.
4. *(Optional)* Tap **Grant Mic** in the app for Voice Dictation.

## Build from Source
Requires JDK 17+ and Android SDK (API 35).

```bash
# Fast zero-dependency SDK build (no Maven download needed):
./build-apk.sh
# Output: TypewriterKeyboard-v2.0.1.apk
```

You can also open the folder directly in **Android Studio** using the included `build.gradle.kts` files.

## Privacy & Credits
- Clipboard history, quick snippets, and your personal learned dictionary are stored **locally on your device** in private `SharedPreferences`. Password fields and Incognito Mode pause learning, suggestions, and clipboard capture.
- Predictions and Glide typing run **100% offline** using bundled frequency dictionaries sourced from [hermitdave/FrequencyWords](https://github.com/hermitdave/FrequencyWords) (MIT / OpenSubtitles), [first20hours/google-10000-english](https://github.com/first20hours/google-10000-english), and [JackShannon/1000-most-common-words](https://github.com/JackShannon/1000-most-common-words).
- Translation runs **offline by default**; network access is only used when you explicitly toggle **Online**.
- Live GIPHY search fetches GIFs from GIPHY when you open the GIF drawer; built-in typewriter stickers are generated **offline on-device**.
- Voice dictation requires `RECORD_AUDIO` permission and routes audio through your device's configured Android `SpeechRecognizer` service.
