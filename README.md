# Typewriter Keyboard (Android APK)

A real system-wide Android `InputMethodService` mechanical typewriter keyboard — **hardware-accelerated with offscreen bitmap deck caching**, **true ergonomic landscape mode with Android 15 edge-to-edge & cutout insets**, a **Tools Hub control center** (✨ Local AI Write, Cursor D-Pad, **Scientific Calculator**, NumPad, Quick Snippets + **Date/Time chips**, Unicode Symbols, Fancy Fonts, One-Handed Mode, Split Landscape, Top Number Row, Incognito Mode), **optional on-device LiteRT-LM AI 2.0 (12 actions + writing profiles + 1,600-char context + chaining + one-tap Hugging Face download or BYO `.litertlm`)**, **persistently signed release APKs (in-place updates with zero conflicts)**, **Voice 2.1 (reliable OS native mic default, session-token safety, recognizer reuse & opt-in lookahead DSP NC)**, **clean global & Hinglish slang + grammar engine (`v2.8.0`)**, **continuous key volume & haptic strength sliders + Mechanical FX 2.0**, **keyboard geometry sliders**, **local JSON Backup & Restore**, **Text Expansion shortcuts (`{date}`/`{time}`)**, **Personal Dictionary editor**, **Clipboard Manager 2.0 (categories, search, edit, OTP exclusion & expiry)**, **Custom Theme Creator**, **5 synthesized mechanical switch sound packs**, **SHARK² Glide / Swipe-to-Type**, **Spacebar Trackpad Cursor Scrubbing**, **Backspace Swipe-Delete-Word**, **Squircle / Wide Ergonomic Spacing + Smart Tap Border Correction**, **18 universal layouts & scripts**, **449,146-word clean `CC BY-SA 4.0` explicit-filtered offline dictionaries**, **1,064 unique emojis**, **built-in live GIPHY search + 12 offline animated GIF stickers**, **36-language live translation + Auto-Detect**, and **53 color themes (26 Classic + 27 Cinematic Dark) + Custom Theme slot + 12 backspace accents**.

## Download APK
- **Latest (`v2.8.1` — `GPL-3.0-or-later`, Persistently Signed):** Grab **`TypewriterKeyboard-v2.8.1.apk`** directly from the **[Releases](https://github.com/altshahid786-debug/TypewriterKeyboard/releases)** tab (automatically built & signed by GitHub Actions CI with our permanent RSA-4096 certificate; no `.litertlm` model bundled).
  - **In-place update from `v2.6.0` / `v2.7.0` / `v2.8.0`:** Installs right over previous persistently signed builds with **zero package conflict**, keeping all settings, personal dictionary, clipboard history, custom theme, and your imported `.litertlm` model intact! *(If upgrading from older debug-signed builds `v1.0.0`–`v2.5.0`, uninstall the old build once — all future updates from `v2.6.0`+ install in-place.)*
- **Previous lightweight build (`v2.2.5`, `1.9 MB`, MIT, no AI runtime):** Still available on **[Releases](https://github.com/altshahid786-debug/TypewriterKeyboard/releases)** (`TypewriterKeyboard-v2.2.5.apk`) for easy rollback if needed.

## What's New in v2.8.1 (Full-Width Landscape Mode Fix)
- **Fixed Cramped / Centered Landscape Layout (`TypewriterKeyView.java`)**:
  - Removed the artificial `keyH * 2.05f` width cap in `addRowKeys()` and `rowH * 1.95f` cap on Row 3 that compressed **`1–0`**, **`Q–P`**, **`A–L`**, and **`Z–M`** into the middle ~60% of wide landscape phones while stretching **Shift** and **Backspace** across the remaining empty sides.
  - **All 5 rows now expand edge-to-edge across the full usable landscape width**, with proportional **Shift** (`13.5%`, `10.5%` on 9+ key scripts) and **Backspace** (`13.5%`), natural half-key stagger on 9-key **`A–L`** home rows matching **`Q–P`** key widths, full-height **Number Row (`1–0`)** and **Bottom Row**, tighter landscape vertical padding (`6dp` top / `5dp` bottom), slightly softened undercarriage rods in landscape, and crisper key/hint sizing (`15.5dp` letters, `13.2dp` digits, `7.4dp` hints).

## What's New in v2.8.0 (Voice 2.1 Reliability, Grammar & Clean Slangs, Key Volume Slider & Roadmap Tools)
- **Voice Engine 2.1 — Reliable Listening (`VoiceEngine.java`, `Prefs.java`, `KeyboardDrawers.java`)**:
  - **Native OS Mic Default (`voice_dsp_nc = false`):** Switched away from forced `VOICE_COMMUNICATION` telephony band-limiting (which crushed mic gain & dropped words on several Android 13–15 devices) to the device's native OS/Google beamforming & neural noise-cancellation pipeline. The **`DSP NC`** pill remains available as an opt-in boost for loud fans/streets.
  - **Upgraded Opt-in `DSP NC` Pipe (API 33+):** Uses `VOICE_RECOGNITION` primary source, gentler **80 Hz Butterworth HPF**, a **true 120 ms zero-duplication lookahead FIFO** (protects soft initial consonants without repeating syllables), gentler `0.45f` attenuation floor, and **EOF-only close on `onEndOfSpeech()`** so `SpeechRecognizer` drains tail PCM before `readFd` closes.
  - **Zero Dead Gaps & Race Safety:** Reuses the bound `SpeechRecognizer` across normal `onResults()` and short `NO_MATCH`/`SPEECH_TIMEOUT` gaps (recreating only on errors or 3+ consecutive empty timeouts), and guards all callbacks with a `sessionToken` so restarted sessions never double-commit text.
- **Grammar Fixes & Clean Slang Support (`HinglishFlowEngine.java`, `PredictionEngine.java`, `TypewriterInputMethodService.java`)**:
  - **Voice grammar fixes:** Fixed intro-comma false positives on slang/idioms (`"No cap bro."`, `"No way man."`, `"Well done bro."`, `"Okay cool thanks."`), fixed `₹` currency backtracking (`"500 actually 600 rupees"` → `"₹600"`), expanded `a`→`an` acronyms (`OTP`, `SMS`, `MBA`, `FAQ`, `HTML`, `HTTP`, `LED`, `NGO`, `XML`, `SQL`, `SSD`, `HDD`), and added `most best`→`best`, `we/they/you was`→`were`, `i seen`→`I saw`, `i done`→`I did`, `childs`→`children`, `peoples`→`people`, `informations`→`information`, `feedbacks`→`feedback`, `today night`→`tonight`, `yesterday night`→`last night`, `cope up with`→`cope with`, `their going`→`they're going`, `they're house`→`their house`, `its too/so/very...`→`it's`, and `thankyou`→`thank you`.
  - **Keyboard grammar & clean slang:** Added `contextualCurrWordFix()` wired into live typing (`he don't`→`doesn't`, `didn't went`→`go`, `could of`→`have`, `i is`→`am`, `everyone are`→`is`, `we was`→`were`, `has went`→`gone`), expanded `contextualPrevWordFix()`, and added a clean (zero-profanity) **global + Indian/Hinglish `SLANG_WORDS` set** (`bruh`, `lowkey`, `highkey`, `fr`, `ngl`, `tbh`, `rizz`, `slay`, `vibe`, `jugaad`, `bindaas`, `mast`, `jhakaas`, `bawaal`, `gazab`, `timepass`, `macha`, etc.) protected from unwanted autocorrect overwrites, surfaced in prefix suggestions, and added to `BIAS_PHRASES` (`97` total `<= 100`).
- **Continuous Key Volume Slider & Mechanical FX 2.0 (`SoundEngine.java`, `Haptics.java`, `MainActivity.java`, `KeyboardDrawers.java`)**:
  - Replaced the 3-step `Low/Med/High` buttons with a smooth **`0%–100%` Key Sound Volume `SeekBar`** with live `%` readout and click preview on release in **both** Companion App **Settings** and the keyboard **`Themes & Feel`** drawer.
  - Added **Haptic Strength (`0%–100%`) `SeekBar`**, **Pitch Variation per Key** toggle, and **Enter Carriage Bell** toggle.
- **Keyboard Geometry Sliders (`TypewriterKeyView.java`, `MainActivity.java`)**:
  - Added **Keyboard Height Scale (`85%–130%`)**, **Key Corner Radius (`4–22 dp`)**, and **Bottom Margin (`0–24 dp`)** `SeekBar`s inside **Settings → Typing & Layout**.
- **Scientific Calculator & Quick Date/Time Chips (`CalcEngine.java`, `KeyboardToolsDrawers.java`)**:
  - Added **`√`/`sqrt`**, **`π`/`pi`**, **`sin`**, **`cos`**, **`tan`** (degrees), **`log`**, **`ln`**, and implicit multiplication (`2π`, `2√9`, `2sin(30)`) with a dedicated scientific button row inside the Calculator drawer.
  - Added 1-tap **`📅 Date`**, **`🕒 Time`**, **`🗓 Now`**, and **`ISO`** quick-insert chips at the top of the **Snippets** drawer.

## What's New in v2.7.0 (Voice 2.0 DSP Noise Cancel, Grammar Fixes & AI 2.0)
- **Voice Engine 2.0 (`VoiceEngine.java` & `KeyboardDrawers.java`)**:
  - **Full-sentence listening (stops dropping half your speech):** Preserves `pendingPartial` across empty results, `NO_MATCH`, `SPEECH_TIMEOUT`, network glitches, and manual Stop; cleanly recreates `SpeechRecognizer` between sessions; raises silence/speech windows (`min 8s/5s`, `complete 4.8s/3.2s`); ducks media volume via `AudioFocus` while listening.
  - **Hardware + Software DSP Noise Cancellation (`NC` pill, default ON):** On Android 13+ (API 33+), pipes 16 kHz mono PCM through Android `NoiseSuppressor` + `AcousticEchoCanceler` + `AutomaticGainControl`, a **95 Hz 2nd-order Butterworth high-pass rumble filter**, an **adaptive noise-floor soft-knee gate**, and a **whisper-safe soft limiter** into `SpeechRecognizer` (`EXTRA_AUDIO_SOURCE`) — with automatic seamless fallback to standard mic if a device's ASR rejects piped audio.
  - **Live settings restart & tail view:** Changing Language Mode, `NC`, or `Hush` mid-dictation flushes pending text and immediately restarts listening; transcript box shows 3 lines anchored to the live tail (`TruncateAt.START`).
  - **Optional `AI Fix` Auto-Polish:** When a local `.litertlm` model is imported, toggle **`AI Fix`** to run on-device neural grammar proofreading automatically after dictation!
- **Stronger Voice Grammar & Punctuation (`HinglishFlowEngine.java`)**:
  - Universal contractions (`im`→`I'm`, `dont`→`don't`, `cant`→`can't`, `youre`→`you're`, `thats`→`that's`, etc.), smart `a`/`an` article correction (skipping `university`/`one`/`upi` etc.), English & `en-IN` spoken grammar fixes (`didn't went`→`didn't go`, `he don't`→`he doesn't`, `could of`→`could've`, `revert back`→`revert`, `more better`→`better`, `their is`→`there is`, `your welcome`→`you're welcome`), introductory-word commas, proper-noun/brand capitalization, and fixed spoken `"period"` false positives (e.g., `"my billing period"`).
- **Local AI 2.0 (`LocalAiEngine.kt`, `AiWritingDrawerView.java`, `MainActivity.java`)**:
  - **3.3× larger context window** (`1,600` chars engine / `1,500` chars drawer capture vs `480`/`400`).
  - **12 writing actions** (added **`Reply`**, **`Expand`**, and bidirectional **`Translate` EN ↔ Hinglish**), **5 Writing Profiles** (`Std`, `Short`, `Full`, `Polite`, `Direct`), **`↪ Chain`** (feed output into next action), **`↻ Retry`**, adaptive `topK` (`16`/`36`), assistant preamble stripper, and **`10m` Idle Auto-Unload** option.
- **Bug Fixes**:
  - **Custom Theme card** now appears directly in both the companion app gallery and keyboard **Themes** drawer for 1-tap switching.
  - **AI Replace** now tolerates CRLF / trailing whitespace mismatches safely instead of falsely failing with `"Text changed"`.
  - Switching Voice Style / Clean / Gram pills immediately re-polishes the displayed transcript.

## What's New in v2.6.0 (Persistent Signing & Priority 1 Roadmap)
- **Persistent Release Signing (Fixes Package Conflicts Forever)**:
  - GitHub Actions now builds signed **`release`** APKs using a permanent RSA-4096 PKCS12 keystore stored securely in GitHub Actions Secrets (`SHA-256: AC:5D:37:4A:10:DB:03:3D:56:30:CF:98:AC:64:B5:F7:ED:17:92:41:60:28:83:28:9F:B7:A4:82:EF:C8:31:8A`).
  - Forks without signing secrets automatically fall back to debug builds.
- **Local Backup & Restore (`Prefs.java` & `MainActivity.java`)**:
  - Export and restore themes, custom palette, languages, typing/sound/voice preferences, text expansions, personal dictionaries, snippets, and pinned clips as a local `.json` file via Android's file picker (`Settings → Backup & Restore`). API keys and local model paths are excluded.
- **Text Expansion Shortcuts (`Prefs.java`, `TypewriterInputMethodService.java`, `MainActivity.java`)**:
  - Expand custom shortcuts automatically on **`Space`** (with Backspace undo!) and use dynamic variables: **`{date}`**, **`{time}`**, **`{datetime}`**, and **`{iso}`** (defaults include `ty`, `omw`, `brb`, `gm`, `gn`, `td`, `tm`, `now`). Manage under **Settings → Text Expansion Shortcuts**.
- **Personal Dictionary Manager (`Prefs.java`, `PredictionEngine.java`, `MainActivity.java`)**:
  - View, add custom names/tech terms (`2–32` chars), and remove individual learned words per language under **Settings → Personal Dictionary**, plus confirmation before resetting all words.
- **Clipboard Manager 2.0 (`Prefs.java`, `KeyboardDrawers.java`, `MainActivity.java`)**:
  - Automatic categorization (**Links**, **Email**, **Phone**, **Code**, **Notes**) with filter chips and badges inside the keyboard drawer.
  - Smart **OTP / verification-code exclusion** toggle (default ON) and configurable **unpinned clip expiry** (`Off` / `24h` / `7d` / `30d`; pinned clips never expire).
  - Full **Search, Edit, Pin & Delete** dialog inside **Settings → Clipboard Manager**.
- **Custom Theme Creator (`TypewriterTheme.java` & `MainActivity.java`)**:
  - Build and live-preview your own theme (Background, Key, and Accent colors via HEX input or quick presets) from the **Themes** tab with automatic contrast-safe rims, text, and drawer styling.

## What's New in v2.5.0 (First GPL-3.0 Release, Clean 449k Dicts & Privacy Hardening)
- **Clean `CC BY-SA 4.0` Dictionaries (`449,146` Words — Zero Unlicensed / LDC Data)**:
  - Rebuilt `en.txt` (`80,000` words) strictly from **hermitdave/FrequencyWords** (`OpenSubtitles 2018`, `CC BY-SA 4.0`) + original curated contractions & Roman Hinglish vocabulary (removed `first20hours/google-10000-english`).
  - Rebuilt **`mr.txt` (`19,999`)**, **`gu.txt` (`20,000`)**, and **`pa.txt` (`20,000`)** from official **Wikimedia Foundation Wikipedia dumps** (`2026-12`, `CC BY-SA 4.0`) — a **20× expansion** replacing the unlicensed `JackShannon/1000-most-common-words` lists.
- **Privacy Hardening (`TypewriterInputMethodService.java` & `AndroidManifest.xml`)**:
  - Disabled Android cloud Auto Backup (`android:allowBackup="false"`) so clipboard history, snippets, and learned words stay strictly on-device.
  - Clipboard listener now ignores copies flagged with Android 13+ **`EXTRA_IS_SENSITIVE`** and skips capture inside detected **password fields**.
- **In-App Open-Source Licenses (`MainActivity.java`)**:
  - Added **Settings → Open-Source Licenses & Notices** dialog documenting `GPL-3.0-or-later`, historical MIT releases (`v1.0.0–v2.4.0`), `CC BY-SA 4.0` wordlists, `Apache-2.0` LiteRT-LM, and unofficial Cinematic Dark palette notices.
- **Repository Cleanup & Audit**:
  - Removed prebuilt `TypewriterKeyboard-v2.2.5.apk` (+ `.idsig`) from `main` root (kept on tag/Release `v2.2.5`), updated **[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)**, and aligned **[LICENSING.md](LICENSING.md)**, **[NOTICE](NOTICE)**, and **[PRIVACY.md](PRIVACY.md)** around **`v2.5.0`** as the first `GPL-3.0-or-later` release.

## What's New in v2.4.0 (One-Tap Model Downloader & 27 Cinematic Dark Themes)
- **One-Tap In-App `.litertlm` Model Downloader (`LocalAiEngine.kt` & `MainActivity.java`)**:
  - Added a **Download a Model (One-Tap)** card right inside the companion app's **AI** tab alongside the existing **Import .litertlm File** document picker:
    - **Gemma 4 E2B IT** (`2.48 GB`, Apache 2.0, ungated) — *Recommended · Best Quality & Hinglish*
    - **Qwen3 0.6B INT4** (`345 MB`, Apache 2.0, ungated) — *Fast & Light · LiteRT-LM 0.19+ GPU & CPU*
    - **Qwen3 0.6B INT8** (`614 MB`, Apache 2.0, ungated) — *Balanced · 4K Context*
    - **Gemma 3 270M IT** (`~304 MB`, gated Gemma license) — **Open HF ↗** link for manual login + Import
  - Supports **Pause & Resume** (HTTP `Range` on `.part` files), HTTPS-only redirects across Hugging Face / Xet CDN, `StatFs` free-space checks, size validation, and rotation-safe progress tracking.
- **27 Cinematic Dark Themes (`TypewriterTheme.java` — `53` Total Themes)**:
  - Added 27 original, high-contrast dark palettes (`min keyInk ≥ 6.2:1`, `text ≥ 16.1:1`, `backspace ink ≥ 4.58:1`) with 6 highlighted **Featured** themes (`Arc Armor`, `Cosmic Four`, `Vibranium Night`, `Astral Sanctum`, `Emerald Trickster`, `Hex Crimson`).
  - Added **`All (53)` · `Classic (26)` · `Cinematic (27)`** filter pills inside the **Themes** tab.
  - *IP Notice:* The Cinematic Dark palettes are unofficial fan-inspired original color schemes using original names and contain no copyrighted artwork, logos, or endorsement/affiliation with Marvel or Disney.

## What's New in v2.3.1 (Full Roadmap Offline AI Upgrade + Release Publishing)
- **9 Offline AI Actions (`LocalAiEngine.kt` & `AiWritingDrawerView.java`)**:
  - Added **`Simplify`**, **`Complete`**, and **`Bullets`** alongside **`Fix`**, **`Rewrite`**, **`Pro`**, **`Friendly`**, **`Hinglish`**, and **`Summary`** — all streaming live on-device with atomic **Replace**, **Insert**, **Copy**, **Stop**, and **Unload**.
- **Custom AI Instruction Sandbox (`MainActivity.java`)**:
  - Added an optional **Custom instruction** input + **`Ask AI`** button (e.g., *"Translate to Hindi"*, *"Reply politely saying I'll call at 7"*) and a scrollable 9-action chip bar inside the **AI** tab.
- **`✨ AI` Voice Polish (`KeyboardDrawers.java`)**:
  - Added a 1-tap **`✨ AI`** button inside the **Flow Voice** drawer (visible whenever a `.litertlm` model is imported and a transcript is ready) to jump straight into AI proofreading of dictated text.
- **Automated GitHub Releases (`.github/workflows/build-apk.yml`)**:
  - Pushing a `v*` tag now builds the APK with Gradle `9.4.1` / AGP `9.2.1` and publishes it directly to GitHub Releases.

## What's New in v2.3.0 (Integrated On-Device LiteRT-LM AI)
- **Keyboard Toolbar `✨ AI` Quick Button (`KeyboardToolbarView.java`)**:
  - Dedicated dual-sparkle **AI** button right on the main keyboard toolbar with a subtle accent ready-dot whenever a model is loaded in RAM (also still accessible via **Tools Hub → ✨ AI Write**).
- **Companion App `Home` Status Tile & `AI` Tab (`MainActivity.java`)**:
  - Upgraded the **Home** overview into a balanced **2×2 grid** (`Theme`, `Language`, `Voice Mic`, and **`Local AI`**) that jumps straight to the **AI** tab.
  - **Import .litertlm Model** via Android document picker with progress bar & cancel, **Test Load / Unload / Remove**, **Backend** (`Auto` / `GPU` / `CPU`), **Idle Auto-Unload**, privacy notice, and **Quick AI Sandbox**.
- **Bring-Your-Own `.litertlm` Model Support (`LocalAiEngine.kt`)**:
  - Powered by **Google AI Edge LiteRT-LM `0.20.0`** (`Gradle 9.4.1`, `AGP 9.2.1`, `Kotlin 2.4.21`, `android.useAndroidX=true`). No `.litertlm` model is ever bundled in git, `assets/`, or the APK.
  - Supports any text `.litertlm` model you import privately into `filesDir/models/` — e.g., **Gemma 3 270M IT** (~250 MB, fastest), **Qwen3 0.6B** (~0.6 GB, balanced), or **Gemma 4 E2B** (~2.58 GB, best quality; 8+ GB RAM recommended).
  - Dedicated single-owner `tw-litertlm` executor, automatic **GPU (OpenCL) → CPU fallback**, configurable **Idle Auto-Unload** (`30s` / `60s` / `2m` / `5m`), streaming `MessageCallback`, and `<think>`/`<thought>` output cleanup.
- **Easy Rollback:** `v2.2.5` remains untouched at commit `86e45dc` and on GitHub Releases. *(Note: `./build-apk.sh` is legacy pre-Gradle; `main` builds via GitHub Actions Gradle CI.)*

## What's New in v2.2.5 (Clean Tabbed Companion App)
- **Removed Replay Intro Button**: Clean minimalist footer showing **`Typewriter Keyboard`** and **`Developed by Md Shahid · v2.2.5`** (the animated intro still plays automatically on fresh launch).
- **Clean 4-Tab Redesign (`Home` · `Themes` · `Languages` · `Settings`)**:
  - Replaced the single long scrolling wall with 4 calm, organized tabs, airy `#F4F6F9` surfaces, rounded white cards with subtle hairline borders, and a blended `#14181E` status bar & header.
  - Replaced clunky `ON`/`OFF` text pills with **sleek sliding capsule switches** separated by clean hairline dividers and **modern segmented controls**.
  - Added quick-overview summary tiles on **Home** (active Theme, Language, and Mic status) and an active-theme banner with live swatch on **Themes** — keeping all 26 themes, 12 backspace colors, 18 languages, and all 23 settings toggles intact.

## What's New in v2.2.4 (Cinematic Animated Typewriter Intro)
- **Full-Screen Mechanical Typewriter Intro (`TypewriterIntroView`)**:
  - Replaced the broken `WRAP_CONTENT` intro splash (which wrapped `"Typewriter"` on narrow layout passes) with a custom full-screen `Canvas`-rendered vintage mechanical typewriter animation.
  - **Live Typing**: Warm archival cream paper rises from a ribbed rubber platen roller with chrome knobs & carriage return lever, typing **`Typewriter`** / **`Keyboard`** character-by-character with a blinking ink cursor, letterpress ink shadow, subtle paper bounce, brass/teal sweeping divider rule, and **`Developed by Md Shahid`** cleanly fitted underneath on one crisp line.
  - **Interactive Mini Mechanics**: Curved 13-bar steel type-basket with flicking striker hammers + teal ink-ring pulse, miniature 3-row chrome-rimmed round keys & Spacebar that depress and glow as each matching letter types, diagonal paper sheen sweep, and soft vintage typewriter clack + brass bell (automatically silenced in Vibrate/Silent mode or when sound is OFF).
  - **Responsive & Safe**: `fitTextSize()` guarantees zero wrapping or clipping on any screen size, respects system bar/cutout insets, supports instant **tap anywhere to skip**, and includes a **`↺ Replay Intro`** button in the app footer.

## What's New in v2.2.3 (App Intro & Developer Credits)
- **App Intro Screen**: Added a smooth dark mechanical intro splash screen on app launch displaying **`Typewriter Keyboard`** with **`Developed by Md Shahid`** underneath in small monospace lettering (with embossed `T` badge, teal divider, gentle fade/scale animation, and tap-to-skip). Skipped on screen rotation and direct mic-permission launches.
- **In-App Credits**: Added **`Developed by Md Shahid`** directly under **`Typewriter Keyboard`** in the companion app header and in a clean footer at the bottom of the app.

## What's New in v2.2.2 (Smart Auto-Punctuation & Context-Aware Contractions)
- **Automatic Contractions & Apostrophes**:
  - Instant auto-punctuation for **all common missing-apostrophe and lowercase `i'` contractions**: `ill`→`I'll`, `i'll`→`I'll`, `i'm`→`I'm`, `i've`→`I've`, `i'd`→`I'd`, `youd`→`you'd`, `theyd`→`they'd`, `itd`→`it'd`, `hed`→`he'd`, `mustnt`→`mustn't`, `aint`→`ain't`, `shant`→`shan't`, `wholl`→`who'll`, `whove`→`who've`, `whatll`→`what'll`, `whatre`→`what're`, `therell`→`there'll`, `therere`→`there're`, `mustve`→`must've`, `mightve`→`might've`, `cmon`→`c'mon`, `someones`→`someone's`, `everyones`→`everyone's`, plus typo variants (`didint`, `dosent`, `shoudnt`, `woudnt`, `coudnt`, `yuore`, `iim`, etc.).
- **Context-Aware Two-Word Auto-Punctuation**:
  - Handles ambiguous English words cleanly so real sentences stay accurate:
    - `ill be there` → `I'll be there` (while `I feel ill` stays `ill`, and `I'll effects` reverts to `ill effects`)
    - `were going` / `Were debugging` → `we're going` / `We're debugging` (while `they were happy` and `were you` stay `were`)
    - `well see` / `Well call` → `we'll see` / `We'll call` (while `well done` and `going well` stay `well`)
    - `id love` → `I'd love` (while `my id card` and uppercase `ID` stay untouched)
    - `its a` / `its time` → `it's a` / `it's time` (while `its own` and `in its time` stay `its`)
    - `hell be`→`he'll be`, `shell go`→`she'll go`, `shed love`→`she'd love`, `wed like`→`we'd like` (with noun/preposition guards).
  - Ambiguous words always surface their contraction (`I'll`, `we're`, `we'll`, `I'd`, `it's`, etc.) in the suggestion bar for 1-tap selection too.
- **Expanded Dotted Abbreviations & Live-Text Triggers**:
  - Added `vs.`, `Jr.`, `Sr.`, `approx.`, `dept.`, `govt.`, `Pvt.`, `Ltd.`, `Inc.`, `esp.`, `Blvd.`, and digit-safe `Ms.` (skips `50 ms`) alongside `Mr.`, `Mrs.`, `Dr.`, `Prof.`, `etc.`, `e.g.`, `i.e.`.
  - Auto-punctuation now runs directly against **live editor text** (inside an atomic `beginBatchEdit()`) before **Space**, **Enter / Send**, and **punctuation keys (`.`, `,`, `!`, `?`, `;`, `:`)** — preventing double periods (`etc` + `.` → `etc.`).

## What's Fixed in v2.2.1 (Fix First-Letter Cutoff & Suggestion Spacing, Restore Classic Style, Remove Animations)
- **Fixed First-Letter Cutoff Bug**: Removed `InputConnection.setComposingRegion()` active-word underlining — in v2.2.0 it caused the next `commitText()` to overwrite the first letter of the word and desync the internal typing buffer.
- **Fixed Suggestion-Click Spacing Disappearing**: Suggestion taps now always read the live editor text via `getTextBeforeCursor(60)` (never a stale buffer) before replacing the current word and committing `word + " "`, so spaces between words are preserved reliably.
- **Restored Classic v2.1.0 Visual Style & Toolbar**: Brought back the classic `KeyboardToolbarView` (always-visible suggestions alongside quick icons, zero auto-collapsing/padding shifts) and classic `TypewriterKeyView` styling (gleaming `2.2dp` chrome rims, curved 19-slot comb, fanned steel rods, and 5-turn coiled springs).
- **Removed Non-Effective Animations & Related Toggles**: Removed `releaseAnims`, hammer flicks, spring compression, **Moving Typewriter Mechanism / Anim Levers**, and **Active-Word Underline** settings.
- **Kept the Useful Fixes**: `ExtractedText` + `setSelection()` cursor movement (`16dp`/`10dp` Spacebar scrubbing + minimal live trackpad overlay shown only while dragging), 2D Touch Trackpad in `Cursor & Edit`, proper-noun/contraction/abbreviation auto-fixes (`india`→`India`, `whatsapp`→`WhatsApp`, `iphone`→`iPhone`, `monday`→`Monday`, `mr`→`Mr.`, `etc`→`etc.`, `eg`→`e.g.`, `couldve`→`could've`, `i`→`I`), fast rollover letter flushing, tightened Glide/Smart Tap thresholds, and the squircle pressed-key eraser fix.

## What's New in v2.2.0 (Animated Typewriter Mechanism, Reliable Cursor & Trackpad, Annotated Words & Clean Layout)
- **Animated Typewriter Mechanism (Toggleable ON/OFF)**:
  - Toggle **Moving Typewriter Mechanism / Anim Levers** independently from static **Levers**. When ON, pressed keys dynamically animate recessed vertical stems, flick steel comb striker hammers above Row 1, **compress both coiled Spacebar springs**, and spring smoothly back (`95ms` damped release curve) with zero `baseBitmap` rebuilds.
- **Fixed Spacebar Cursor + Live Overlay + Dedicated Cursor Pad**:
  - Upgraded cursor movement to use **`ExtractedText` + `InputConnection.setSelection()`** directly (with DPAD fallback for custom WebViews) so cursor scrubbing works reliably across modern Android apps.
  - Responsive **`16dp` deadzone / `10dp` step** with a **live Spacebar Trackpad overlay** (accent rail, moving thumb knob, `±steps` readout).
  - Added a dedicated **1-tap `◁|▷` Cursor icon** right on the toolbar plus a **2D Touch Trackpad strip** inside the Cursor & Edit drawer.
- **Word Annotations & Proper-Noun / Contraction Auto-Fix**:
  - Fixed case-sensitive `directFix` checks so proper nouns, days, months (skipping ambiguous `may`/`march`), cities, festivals, languages, brands, contractions, and abbreviations auto-annotate cleanly (`india`→`India`, `whatsapp`→`WhatsApp`, `iphone`→`iPhone`, `monday`→`Monday`, `mr`→`Mr.`, `etc`→`etc.`, `eg`→`e.g.`, `couldve`→`could've`, `i`→`I`).
  - Added **Active-Word Underline** (`setComposingRegion()`, toggleable) and micro-annotated suggestion chips (`AUTO`, `Aa`, `’`, `ABBR`, `★`) rendered cleanly via `SpannableString` without altering the inserted text.
- **Cleaner Layout & Mistyping Fixes**:
  - Smart **dual-mode toolbar**: spacious action rail when idle (`Themes`, `Cursor`, `Voice`, `GIF`, `Translate`, `Clipboard`, `Tools`), automatically expanding to **3 wide untruncated suggestion chips** while typing (expandable anytime via `⋯`).
  - Refined aligned vertical undercarriage stems (removing crisscrossing rod clutter), thinner `1.35dp` metallic rims, softer shadows, balanced spacing, subtle corner hints, and fixed the squircle pressed-key eraser.
  - **Fast rollover flush** emits held letters in exact order before `Space`/`Backspace`/`Enter`; raised Glide start threshold (`max(42dp, 1.15×keyW)`) and tightened Smart Tap seam bias (`13%`, `>=0.55` vs `<=0.12`).

## What's New in v2.1.0 (394k Clean Dicts, Smart Tap Spacing & Wispr-Style Hinglish Voice)
- **Expanded 393,855-Word Clean Dictionaries (Up from 118,890)**:
  - **English (`81,982` words)** merging OpenSubtitles frequency words, broad English vocabulary, and **~278 promoted Hinglish & Indian-English words** (`haan`, `nahi`, `bhai`, `yaar`, `biryani`, `diwali`, `whatsapp`, etc. at high priority ranks) with stray contraction fragments stripped.
  - Expanded 14 multilingual dictionaries (`es`, `fr`, `de`, `pt`, `it`, `tr`, `id`, `ru`, `ar`: `25,000` each; `bn`: `22,000`; `hi`: `20,628`; `ta`: `19,188`; `te`: `12,754`; `ur`: `9,577`).
- **Explicit-Word Filter (Offline + Runtime)**:
  - Bundled `explicit_block.txt` (`855` filtered terms) scrubbed from all dictionaries at build time and enforced at runtime in `PredictionEngine` (with an on/off **No Explicit / Block Explicit** toggle in Settings). Suggestions, autocorrect, glide, and learned words never recommend explicit words.
- **Stronger Autocorrect**:
  - Added **83+ everyday English & Hinglish typo fixes** (`helo`, `tomorow`, `hapy`, `beleive`, `recieve`, `freind`, `mornig`, `thnaks`, `biryni`, `nhi`, `bht`, `achaa`, `watsp`, etc.) and smarter `preferFuzzy` / `autoTarget` thresholds so common misspellings still auto-correct on Space even when obscure words exist as prefixes.
- **Roomier Buttons, Contiguous Hit Zones & Smart Tap Correction**:
  - New **Squircle** keycap shape (default; classic **Round** still selectable) and **Wide** ergonomic spacing (`3dp` portrait side padding + taller `268dp` portrait / `168dp` landscape comfort heights).
  - Full-cell contiguous per-row Voronoi `hitRect` touch zones eliminate dead gaps between keys and protect Row 3 (`b/n/m`) from accidental Spacebar edge hits.
  - **Smart Tap Border Correction**: Gently biases outer `18%` horizontal seam taps toward the more likely next letter predicted by `PredictionEngine.likelyNextLetters()`.
- **Wispr Flow–Style Hinglish Voice Dictation (`HinglishFlowEngine`)**:
  - **100% offline, zero-key post-processor** turning raw speech transcripts into polished text: Devanagari → natural Roman Hinglish (`280+` curated conversational words + rule-based phonetic fallback with word-final schwa deletion), filler & stutter removal (protecting intentional Hindi reduplications like `dheere dheere`), self-correction backtrack cleanup (`"5 actually 6 pm"` → `"6 pm"`, `"5 baje nahi 6 baje"` → `"6 baje"`), spoken punctuation/newline voice commands, `₹`/time normalization (`five pm` → `5 pm`, `500 rupees` → `₹500`), smart auto-punctuation with English & Hinglish question detection, and **4 output styles** (`Polish`, `Chat`, `Formal`, `Bullets`).
  - Uses Android 13+ `EXTRA_BIASING_STRINGS` with Hinglish vocabulary + learned personal words, plus mode selector (`Hinglish` / `हिन्दी` / `English` / `Auto`) and **↶ Undo** inside the Voice drawer. *(Note: Raw acoustic recognition still relies on Android's installed `SpeechRecognizer` service, e.g., Google app; unlike cloud-paid Wispr Flow, all Flow polishing runs offline on-device.)*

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
- **449,146-Word Clean `CC BY-SA 4.0` Offline Dictionaries & QWERTY-Weighted Auto-Correct**:
  - **English (`80,000` words)** built strictly from `hermitdave/FrequencyWords` (`OpenSubtitles 2018`, `CC BY-SA 4.0`) + original curated contractions & Roman Hinglish chat terms.
  - **17 Multilingual Dictionaries**: `es`, `fr`, `de`, `pt`, `it`, `tr`, `id`, `ru`, `ar` (`25,000` each), `bn` (`22,000`), `hi` (`20,628`), `gu`, `pa` (`20,000` each), `mr` (`19,999`), `ta` (`19,188`), `te` (`12,754`), and `ur` (`9,577`).
  - Weighted Damerau-Levenshtein scoring, explicit-word filtering (`explicit_block.txt`), zero tiny filler spam after long words, personal learned dictionary, and Unicode-safe Space autocorrect with instant Backspace undo.
- **1,064 Unique Emojis + Quick Mood Filters**: 9 categories, 6 skin tones, quick mood filters, and one-tap `GIF ▸` shortcut. *(Uses Android's native system color emoji font.)*
- **Wispr Flow–Style Hinglish Voice Dictation**: Dictate in **Hinglish**, **हिन्दी**, **English**, or **Auto** (18 locales) with offline Devanagari → Roman Hinglish conversion, filler/stutter cleanup, backtrack self-corrections, spoken punctuation commands, ₹/time formatting, 4 output styles (`Polish`/`Chat`/`Formal`/`Bullets`), Android 13+ biasing hints, whisper silence windows, top-5 alternate chips, Undo, and live RMS VU meter.
- **18 Universal Keyboard Layouts & Scripts**: `en`, `es`, `fr` (`AZERTY`), `de` (`QWERTZ`), `pt`, `it`, `tr`, `id`, `ru` (`ЙЦУКЕН`), `hi`, `mr`, `bn`, `ta`, `gu`, `pa`, `te`, `ur` (RTL), `ar` (RTL).
- **36-Language Translation Bar + Auto-Detect**: Offline glossary + opt-in Online mode covering 36 world languages with RTL output support.
- **Clipboard Manager**: Auto-capture (paused in Incognito, password fields, and Android 13+ `EXTRA_IS_SENSITIVE` copies), pin/unpin favorites, `+ Pin Text`, delete/clear, and smart-spaced tap-to-insert.
- **Companion Setup & Test App**: 2-step **Enable → Switch** setup, live interactive preview keyboard, 18-language manager, 53-theme gallery (26 Classic + 27 Cinematic Dark), 12 backspace colors, **AI** tab (one-tap downloader, BYO import & custom sandbox), Flow Voice / Mic permission controls, Key Shape/Spacing/Smart Tap/Explicit Filter toggles, **Open-Source Licenses & Notices** dialog, and full Layout/Landscape/Pro Tools settings.

## Install on Android
1. Download `TypewriterKeyboard-v2.5.0.apk` from **[Releases](https://github.com/altshahid786-debug/TypewriterKeyboard/releases)**. *(For the lightweight 1.9 MB MIT build without LiteRT-LM AI, pick `TypewriterKeyboard-v2.2.5.apk`.)*
2. Open the APK on your Android phone (allow *Install unknown apps* if prompted). *Note: GitHub Actions debug builds generate a fresh keystore per run, so upgrading over an earlier CI-built APK may require uninstalling the old build first.*
3. Launch **Typewriter Keyboard**, tap **1. Enable Keyboard**, then **2. Switch Keyboard**.
4. *(Optional)* Open the **AI** tab to download **Qwen3 0.6B** (`345 MB`) or **Gemma 4 E2B** (`2.48 GB`) with one tap, or import your own `.litertlm` file.
5. *(Optional)* Tap **Grant Mic** in **Settings** for Voice Dictation.

## Build from Source
Requires JDK 17+, Android SDK (API 35, Build-Tools `36.0.0`), and Gradle `9.4.1` (AGP `9.2.1` + Kotlin `2.4.21`).

```bash
# Full build with LiteRT-LM 0.20.0 (same command GitHub Actions CI runs):
gradle assembleDebug --stacktrace --no-daemon
# Output: app/build/outputs/apk/debug/app-debug.apk
```

*(Note: `./build-apk.sh` is the legacy pre-Gradle script for `v2.2.5`.)* You can also open the folder directly in **Android Studio** using the included `build.gradle.kts` files.

## Privacy & Security
Typewriter Keyboard has **no developer-operated backend servers, ads, analytics, or telemetry**. Typing, 449,146-word dictionary predictions, explicit-word filtering, Glide typing, Hinglish Flow voice post-processing, and **Local AI inference** run **100% offline on-device**.

Network access is used only by four optional features:
- **Voice Dictation (`RECORD_AUDIO`)**: Uses your device's configured Android `SpeechRecognizer` (`EXTRA_PREFER_OFFLINE = false`), which may process audio on your speech provider's servers (on Android 13+, up to 100 biasing terms including local learned words are also passed).
- **Online Translation** *(off by default)*: Sends up to 200 characters before the cursor over HTTPS to `translate.googleapis.com` **only** when toggled **ON** (disabled in password fields).
- **Live GIF Search / Trending**: Connects to GIPHY (`api.giphy.com` + CDN) when you open or search the GIF drawer; the 12 built-in typewriter stickers stay offline.
- **One-Tap AI Model Download** *(opt-in)*: Fetches ungated Apache 2.0 `.litertlm` files over HTTPS from `huggingface.co` only when you tap **Download** or **Resume** in the **AI** tab (zero typed text is ever sent).

*Privacy hardening (`v2.5.0`+):* `android:allowBackup="false"` excludes clipboard history, snippets, and learned words from Android cloud Auto Backup. Password fields pause suggestions, autocorrect, learning, double-space period, live translation, clipboard capture, and Local AI. The clipboard listener also ignores Android 13+ `EXTRA_IS_SENSITIVE` copies (still enable **Incognito Mode** when copying secrets from older apps that omit that flag). See **[PRIVACY.md](PRIVACY.md)** for full details, permissions, storage paths, and data deletion steps.

## Credits
- Bundled offline dictionaries (`CC BY-SA 4.0`):
  - **[hermitdave/FrequencyWords](https://github.com/hermitdave/FrequencyWords)** (`OpenSubtitles 2018` — 15 languages including `en.txt`; `CC BY-SA 4.0` for content, MIT for code).
  - **Wikimedia Foundation Wikipedia dumps (`2026-12`)** (`mr.txt`, `gu.txt`, `pa.txt`; `CC BY-SA 4.0`).
- See **[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)** for the full license inventory (including `Apache-2.0` LiteRT-LM and external service terms).
- Developed by **Md Shahid**.

## Roadmap
Planned features, experimental ideas, and upcoming milestones are tracked in **[ROADMAP.md](ROADMAP.md)**. *(Items listed there are proposed future work, not currently available functionality.)*

## License & Ownership
Copyright © 2026 **Md Shahid**. All rights reserved, except where expressly stated otherwise.

- **`v2.5.0` & future Community Edition releases:** Licensed under the **[GNU General Public License v3.0 or later (`GPL-3.0-or-later`)](LICENSE)** (**`v2.5.0`** is the first tagged GPL-licensed release).
- **Historical releases (`v1.0.0` – `v2.4.0`):** Remain under the **MIT License** (tag `v2.4.0` at `992ba78` shipped with MIT; previously granted MIT permissions remain intact).
- **Licensing Policy & Commercial Edition:** See **[LICENSING.md](LICENSING.md)** for full details on ownership, separate commercial licensing, branding restrictions, third-party components, and contributions.
- **Attribution & Notices:** See **[NOTICE](NOTICE)** and **[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)** (also viewable in-app under **Settings → Open-Source Licenses & Notices**).
