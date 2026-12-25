# Typewriter Keyboard (Android APK)

A real system-wide Android `InputMethodService` keyboard styled after a vintage mechanical typewriter — featuring **18 universal keyboard layouts & scripts**, double-rimmed chrome circular keycaps, curved comb slots, animated steel lever arms, coiled helical spacebar springs, customizable enameled backspace accents, synthesized mechanical clack audio, a built-in Clipboard manager, **1,064 unique emojis** with mood filters, **GIFs & GIPHY integration**, **whisper-tuned continuous Voice Dictation**, **36-language live translation + Auto-Detect**, Ghost kaomoji stickers, and **20 full color themes + 12 backspace accents**.

## Download APK
Grab the ready-to-install APK from the **[Releases](https://github.com/altshahid786-debug/TypewriterKeyboard/releases)** tab (`TypewriterKeyboard-v1.5.0.apk`), or download the latest build from **Actions → Build Android APK**.

## Features
- **Crisp Mechanical Haptic Feedback (v1.5.0)**: Dedicated `Haptics` engine using Android 13+ `VibrationAttributes.USAGE_TOUCH`, Android 10+ hardware effects (`EFFECT_TICK` / `EFFECT_CLICK` / `EFFECT_HEAVY_CLICK`) verified via `areEffectsSupported()` with tuned ERM amplitude fallbacks, **Soft / Crisp / Heavy** key feel profiles, subtle slide ticks on long-press strips & key drags, live haptics in the companion preview keyboard, and an in-keyboard **Haptics ON/OFF + Feel** control inside the Themes drawer.
- **Built-In Live GIPHY Search & Stickers (No Key Setup)**: Live GIPHY Trending & Search works straight out of the box with zero API key setup — plus **12 built-in animated 4-frame looping GIF89a typewriter stamp stickers** (`Stickers` tag, works offline). Sends real GIFs via `InputConnection.commitContent()` (with automatic link fallback for apps that don't accept rich media).
- **Smart Auto-Correct & 118,890-Word Offline Dictionaries**:
  - **English (`34,664` words)** merging everyday spoken frequency words, Google 20k web/tech vocabulary, contractions, Indian-English & Hinglish chat terms.
  - **17 Multilingual Dictionaries**: `es`, `fr`, `de`, `pt`, `it`, `tr`, `id`, `ru`, `ar`, `bn` (`6,000` words each), `hi`, `ta`, `te` (`5,500` each), `ur` (`5,000`), and `mr`, `gu`, `pa` (`891–941` each).
  - **QWERTY-Proximity Weighted Damerau-Levenshtein**: Scores adjacent key slips, transpositions (`teh`→`the`, `frined`→`friend`), repeated double letters (`embarasing`→`embarrassing`), missing vowels, shared prefix/suffix, and length closeness.
  - **Zero Small-Word Filler Spam**: Never replaces or clutters a bigger typed word with unrelated tiny fillers (`the`, `and`, `to`, `Hello`). Valid complete words stay centered with genuine longer extensions only; unused chips stay clean and blank.
  - **Personal Learned Dictionary**: Learns custom names, slang, and terms locally when you tap the left verbatim chip (or type a custom word twice).
  - **Unicode-Safe Space Auto-Correct + Backspace Undo**: Works across Latin accents (`manana`→`mañana`, `fur`→`für`, `nao`→`não`, `gunaydin`→`günaydın`) and Indic/Arabic/Cyrillic scripts.
- **20 Color Themes & 12 Backspace Key Accents**: Classic Ivory, Midnight Obsidian, Vintage Brass, Rose Gold Blush, Matcha Sage, Royal Navy, Cyber Cyan, Lavender Frost, Terracotta Clay, Forest Emerald, **Sakura Pearl**, **Sunset Amber**, **Arctic Ice**, **Steampunk Bronze**, **Espresso Roast**, **Mint Cream**, **Burgundy Velvet**, **Graphite Lime**, **Oceanic Teal**, and **Champagne Silk** — paired with 12 enameled backspace colors (Classic Red, Cobalt Blue, Emerald, Amber Gold, Berry Rose, Graphite, Coral Sunset, Royal Violet, Teal Wave, Electric Lime, Terracotta, Pearl White).
- **1,064 Unique Emojis + Quick Mood Filters**: 9 categories (`Recently Used`, `Smileys`, `Hands & People`, `Hearts & Vibes`, `Animals & Nature`, `Food & Drink`, `Activities & Sports`, `Travel & Culture`, `Objects & Flags`), 6-swatch skin-tone selector, quick mood pills (`Love`, `Funny`, `Party`, `India`, `Fire`, `Sad`, `Hand`), and a one-tap `GIF ▸` shortcut. *(Uses Android's native system color emoji font for broad compatibility across all apps.)*
- **Whisper-Tuned Continuous Voice Dictation**: Tap the toolbar **Mic** icon to dictate in any of the 18 keyboard locales (`en-IN`, `hi-IN`, `ur-PK`, `ar-SA`, etc.). **Whisper Boost** extends silence tolerances (`4.0s` min / `3.2s` complete / `2.8s` possible), uses cloud neural recognition (`EXTRA_PREFER_OFFLINE = false`), returns **top-5 alternate candidate chips** for quick tap-to-replace, auto-restarts continuously on timeout/no-match, and displays a boosted live RMS VU meter. *(Note: raw microphone preamp gain is controlled internally by Android's `SpeechRecognizer` service.)*
- **18 Universal Keyboard Layouts & Scripts** *(swipe Spacebar left/right to cycle, hold Spacebar to open picker, or pick in the companion app)*:
  - **Americas / Europe**: English (`QWERTY`), Spanish (`Ñ` + accents), French (`AZERTY`), German (`QWERTZ`), Portuguese (`Ç` + accents), Italian, Turkish (`Ş Ö Ç ğ ı`), Indonesian, Russian (`ЙЦУКЕН` Cyrillic)
  - **South Asia**: Hindi (`हिन्दी`), Marathi (`मराठी` + `ळ`), Bengali (`বাংলা`), Tamil (`தமிழ்`), Gujarati (`ગુજરાતી`), Punjabi (`ਪੰਜਾਬੀ` Gurmukhi), Telugu (`తెలుగు`)
  - **Middle East (RTL)**: Urdu (`اردو`), Arabic (`العربية`)
- **Mechanical Typewriter Visuals**: 60fps `Canvas`-rendered chrome-rimmed circular keycaps, serif legends (with crisp native shaping for Indic/Arabic/Urdu), subtle top-right hold-key hints, 19 curved comb slots, brushed steel lever rods that dip when pressed, coiled springs beneath the spacebar, enameled backspace key, floating pop-up preview, and iOS-style home bar.
- **Long-Press Numbers, Symbols & Accents**: Hold any key for `300ms` (with a soft haptic bump) to pop up a slide-to-select strip (`1`–`0`, symbols, punctuation, plus native digits & vowel/matra accents on every script).
- **36-Language Translation Bar + Auto-Detect**: Inline live translation strip with Auto-Detect source, RTL support, quick phrase chips, offline glossary, and opt-in Online mode covering 36 world languages.
- **Clipboard Manager**: Auto-captures copied text while active, pin/unpin favorites, `+ Pin Text`, delete/clear, and smart-spaced tap-to-insert.
- **Synthesized Typewriter Audio & Haptics**: Pure Java PCM WAV synthesizer via `SoundPool` for zero-latency mechanical clacks, spacebar thud, backspace snap, and carriage bell *ding!*.
- **Companion Setup & Test App**: 2-step **Enable → Switch** setup, live interactive preview keyboard (with sound & haptics), 18-language manager, 20-theme gallery, 12 backspace colors, Voice/Mic permission & Whisper settings, and feel/sound/haptics toggles.

## Install on Android
1. Download `TypewriterKeyboard-v1.5.0.apk` from Releases.
2. Open the APK on your Android phone (allow *Install unknown apps* if prompted).
3. Launch **Typewriter Keyboard**.
4. Tap **1. Enable Keyboard** and toggle **Typewriter Keyboard** ON.
5. Tap **2. Switch Keyboard** and pick **Typewriter Keyboard**.
6. *(Optional)* Tap **Grant Mic** in the app for Voice Dictation.

## Build from Source
Requires JDK 17+ and Android SDK (API 35).

```bash
# Fast zero-dependency SDK build (no Maven download needed):
./build-apk.sh
# Output: TypewriterKeyboard-v1.5.0.apk
```

You can also open the folder directly in **Android Studio** using the included `build.gradle.kts` files.

## Privacy & Credits
- Clipboard history and your personal learned dictionary are stored **locally on your device** in private `SharedPreferences`.
- Predictions run **100% offline** using bundled frequency dictionaries sourced from [hermitdave/FrequencyWords](https://github.com/hermitdave/FrequencyWords) (MIT / OpenSubtitles), [first20hours/google-10000-english](https://github.com/first20hours/google-10000-english) (Google Web Trillion Word Corpus), and [JackShannon/1000-most-common-words](https://github.com/JackShannon/1000-most-common-words).
- Translation runs **offline by default**; network access is only used when you explicitly toggle **Online**.
- Live GIPHY search fetches GIFs from GIPHY when you open the GIF drawer; built-in typewriter stickers are generated **offline on-device**.
- Voice dictation requires `RECORD_AUDIO` permission and routes audio through your device's configured Android `SpeechRecognizer` service (e.g., Google app).
