# Privacy Policy — Typewriter Keyboard

**Last updated:** December 28, 2026  
**Developer:** Md Shahid  
**App ID:** `com.typewriter.keyboard`  
**Repository:** [altshahid786-debug/TypewriterKeyboard](https://github.com/altshahid786-debug/TypewriterKeyboard)

Typewriter Keyboard does **not** run any developer-operated backend servers, analytics SDKs, ad networks, or crash-reporting trackers. Everything typed on the keyboard stays on your device **except** when you explicitly use one of the optional network-capable features described below (Voice Dictation, Online Translation, live GIF search, or one-tap AI model download).

---

## Quick Overview

| Feature | Where It Runs | Internet Required? | Sent Off-Device? |
| :--- | :--- | :--- | :--- |
| Typing, layouts (18), key sound & haptics | On-device | No | Nothing |
| Predictions, autocorrect, contractions & Glide (449,146-word offline dicts) | On-device | No | Nothing |
| Explicit-word filter (855 terms) | On-device | No | Nothing |
| Clipboard history (max 80 items, OTP skipped), snippets & recent emojis (max 24) | On-device (`SharedPreferences`) | No | Nothing* |
| Offline translation glossary | On-device | No | Nothing |
| **Local AI Writing Assistant (`LiteRT-LM 0.20.0`, `.litertlm`)** | On-device | No (inference) | Nothing (typed text never leaves device) |
| **One-Tap AI Model Download** *(opt-in)* | Hugging Face HTTPS CDN | Yes (only when tapped) | Standard HTTPS GET request (`User-Agent`, IP, optional `Range` header); zero typed text |
| Calculator, NumPad, Symbols, Unicode Fonts, Kaomoji & 12 built-in GIF stickers | On-device | No | Nothing |
| **Voice Dictation (`SpeechRecognizer`)** | Device speech engine (may use cloud) | Usually yes** | Audio + up to 100 biasing words (Android 13+) sent to your device's configured speech provider |
| **Flow Voice polishing (`HinglishFlowEngine`)** | On-device | No | Nothing (runs locally on transcripts) |
| **Online Translation** *(off by default)* | Google Translate endpoint | Yes | Up to 200 characters before the cursor sent when toggled **ON** |
| **Live GIF Search / Trending** | GIPHY API & CDN | Yes | Search query & standard HTTP metadata sent when GIF drawer is opened/searched |

\* *`android:allowBackup="false"` keeps app storage off Android cloud Auto Backup. Optional manual JSON Backup & Restore exports only to the local location you pick and excludes API keys & model paths.*  
\*\* *Depends on your device's configured Android `SpeechRecognizer` service.*

---

## Permissions Requested (`AndroidManifest.xml`)

| Permission | Purpose |
| :--- | :--- |
| `VIBRATE` | Haptic key feedback (`Haptics.java`). |
| `RECORD_AUDIO` | Optional runtime permission used **only** when you tap the Voice Dictation microphone (`VoiceEngine.java`). |
| `INTERNET` | Used **only** for optional Online Translation (`TranslatorEngine.java`), live GIPHY search/downloads (`GifEngine.java`, `KeyboardDrawers.java`), and opt-in one-tap `.litertlm` downloads from Hugging Face (`LocalAiEngine.kt`). |

No contacts, location, camera, SMS, call log, or external storage permissions are requested.

---

## What Stays Strictly On-Device

- **Keystrokes & Text Processing:** Key events, SHARK² Glide swipe paths, predictive lookups, context-aware contractions, autocorrect, explicit-word filtering, and `HinglishFlowEngine` voice transcript polishing all run locally on your device. No keystroke logs are collected or uploaded.
- **Local App Preferences (`typewriter_kb_prefs`, `MODE_PRIVATE`):** Stored privately in app sandboxed `SharedPreferences`:
  - Appearance and feature settings (theme, backspace accent, height, spacing, sound pack, volume, enabled languages, toggles).
  - Personal learned dictionary (`user_words_<lang>`).
  - Clipboard history (`clips_json`, capped at **80 items**).
  - Quick snippets (`snippets_json`).
  - Recent emojis (`recent_emojis`, capped at **24 items**).
  - Optional user-provided custom GIPHY key (`giphy_api_key`, empty by default).
- **Local App Files & Cache (`getFilesDir()` / `getCacheDir()`):**
  - `.litertlm` AI model file (`files/models/<name>.litertlm`, either downloaded directly from Hugging Face when you tap **Download** or copied via Android's document picker; never bundled in the APK and never uploaded). Paused downloads are temporarily held as `files/models/dl_<id>.part` until resumed or removed.
  - LiteRT-LM runtime cache (`cache/litertlm_<hash>`) for faster subsequent loads.
  - Synthesized WAV sound effects (`cache/tw_sfx_v2`).
  - Downloaded GIF files (`cache/gifs`), exposed on demand to target apps via `GifFileProvider` (`exported="false"`, `grantUriPermissions="true"`).

---

## Features That Can Send Data Over the Internet

### 1. Voice Dictation (`VoiceEngine.java` + `HinglishFlowEngine.java`)
- Voice Dictation only activates after you grant `RECORD_AUDIO` permission and tap the microphone button.
- It delegates audio capture and speech-to-text recognition to **your device's configured Android `SpeechRecognizer` service** (for example, Google Speech Services) using the device's native OS mic pipeline by default (`DSP NC` is opt-in on Android 13+).
- Note that `VoiceEngine.java` sets `RecognizerIntent.EXTRA_PREFER_OFFLINE = false` so the recognizer can use cloud neural acoustic models for better quiet-speech and Hinglish accuracy. That means microphone audio may be transmitted to and processed by your device's speech recognition provider under **their** privacy policy.
- On **Android 13+ (API 33+)**, the app passes up to 100 biasing strings via `EXTRA_BIASING_STRINGS` to improve recognition accuracy (97 curated Hinglish, English, and clean slang phrases from `HinglishFlowEngine.BIAS_PHRASES` for Hinglish/Hindi/English modes, plus words from your local `user_words_en` learned dictionary).
- Once text transcripts are returned to the keyboard, **all Flow polishing** (Devanagari-to-Roman Hinglish conversion, filler/stutter removal, self-correction cleanup, ₹/time formatting, and smart punctuation) runs **100% offline on-device**.

### 2. Online Translation (`TranslatorEngine.java`)
- Translation runs **offline by default** (`online_translate = false`), using the built-in curated phrase and glossary tables.
- Online Translation is **opt-in**: only when you explicitly toggle **Online** ON does the keyboard send the text before your cursor (up to 200 characters) over HTTPS to `https://translate.googleapis.com/translate_a/single` (Google Translate) along with source/target language codes.
- Online Translation is automatically suppressed inside detected password fields.
- Leaving **Online** OFF keeps translation completely offline.

### 3. Live GIF Search & Trending (`GifEngine.java`, `KeyboardDrawers.java`)
- The **12 built-in animated typewriter stickers** are generated **100% offline** on-device.
- Opening the **GIF drawer** or entering a search query connects over HTTPS to GIPHY's API (`https://api.giphy.com/v1/gifs/trending` or `https://api.giphy.com/v1/gifs/search`) and downloads preview thumbnails and selected GIFs from GIPHY's CDN into `cache/gifs`.
- Standard request data (your GIF search term, rating filter `pg-13`, IP address, and standard HTTP headers) is handled by GIPHY under GIPHY's privacy policy.
- A built-in GIPHY API key is bundled in the APK so search works without manual setup (do not reuse that key for unrelated projects).

### 4. One-Tap AI Model Download (`LocalAiEngine.kt`) *(opt-in)*
- No network request is made unless you explicitly tap **Download** (or **Resume**) on a model in the companion app's **AI** tab.
- Downloads fetch ungated Apache 2.0 `.litertlm` files strictly over HTTPS from `huggingface.co` (and its HTTPS CDN redirects) directly into private app storage (`files/models/`). Only standard HTTP metadata (`User-Agent: TypewriterKeyboard-Android/2.8.0`, IP address, optional `Range` resume header) is sent — **never** typed text, clipboard contents, or device identifiers.
- Once downloaded, all AI inference runs **100% offline on-device** with LiteRT-LM `0.20.0`.

---

## Sensitive Fields & Incognito Mode

- **Password / PIN fields** (detected via `EditorInfo.inputType` password variations): automatically pause **suggestions, autocorrect, text expansion, personal-word learning, double-space period, live translation, and the Local AI Writing Assistant**.
- **Incognito Mode** (toggle in Tools Hub or Settings): pauses **clipboard auto-capture** and **personal-word learning**.

---

## Backups & Current Limitations

To be transparent about how the current codebase behaves (`v2.8.0`):

1. **Android Auto Backup Disabled (`android:allowBackup="false"`):** Starting in `v2.5.0`, `AndroidManifest.xml` disables cloud Auto Backup so `typewriter_kb_prefs` (clipboard history, snippets, and learned words) stay strictly on your device.
2. **Optional Local Backup & Restore (`v2.6.0`):** Companion app → **Settings → Backup & Restore** lets you export/restore settings, custom theme colors, text expansions, personal dictionaries, snippets, and pinned clips as a local `.json` file via Android's document picker. API keys (`giphy_api_key`) and device-local model paths are excluded.
3. **Sensitive & OTP Clipboard Filtering (`v2.5.0`–`v2.6.0`):** The clipboard listener skips capture inside detected **password fields**, ignores copies marked with Android 13+ **`ClipDescription.EXTRA_IS_SENSITIVE`** (plus `"android.content.extra.IS_SENSITIVE"` on older APIs), skips likely **OTP / verification codes** by default (toggleable), and expires unpinned clips automatically (`7d` default; `Off`/`24h`/`7d`/`30d`). *Some legacy apps may not flag secrets — enable **Incognito Mode** when copying untagged passwords.*
4. **Unofficial Translation Endpoint:** When Online Translation is toggled ON, it calls `translate.googleapis.com/translate_a/single` directly over HTTPS. Do not enable Online Translation while typing confidential information.

---

## How to Control or Delete Your Data

- **Delete AI model, partial downloads & cache:** Companion app → **AI tab → Remove** (deletes `files/models/` including any `.part` files and its `cache/litertlm_*` folder).
- **Delete learned words:** Companion app → **Settings → Reset Learned Dictionary** (or inside the IME Settings drawer).
- **Delete clipboard history:** Open the **Clipboard drawer** on the keyboard and delete individual items or clear history.
- **Stop voice audio access:** Revoke **Microphone** permission for Typewriter Keyboard in Android App Info.
- **Stop online translation:** Keep **Online Translation** toggled **OFF** in Settings or the Translate bar.
- **Stop live GIF requests:** Avoid opening the **GIF** drawer (use the Emoji picker or built-in offline stickers).
- **Erase everything:** Clear app storage or uninstall **Typewriter Keyboard** from Android Settings.

---

## Contact & Source Audit

Because this project is open source (`v2.5.0`+ under [`GPL-3.0-or-later`](LICENSE); historical releases `v1.0.0–v2.4.0` under MIT — see [LICENSING.md](LICENSING.md) and [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)), you can inspect every network call and storage path directly in the repository:
- Network: `TranslatorEngine.java`, `GifEngine.java`, `KeyboardDrawers.java`, `LocalAiEngine.kt`
- Voice: `VoiceEngine.java`, `HinglishFlowEngine.java`
- Storage & Backup: `Prefs.java`, `TypewriterInputMethodService.java`, `GifFileProvider.java`, `app/src/main/AndroidManifest.xml`

For privacy questions or security reports, open an issue at [github.com/altshahid786-debug/TypewriterKeyboard/issues](https://github.com/altshahid786-debug/TypewriterKeyboard/issues).
