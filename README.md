# Typewriter Keyboard (Android APK)

A real system-wide Android `InputMethodService` keyboard styled after a vintage mechanical typewriter — featuring **18 universal keyboard layouts & scripts**, double-rimmed chrome circular keycaps, curved comb slots, animated steel lever arms, coiled helical spacebar springs, a vivid red enameled backspace key, synthesized mechanical clack audio, a built-in Clipboard manager, an iOS-style Emoji picker, **36-language live translation + Auto-Detect**, Ghost kaomoji stickers, and **10 full color themes**.

## Download APK
Grab the ready-to-install APK from the **[Releases](https://github.com/altshahid786-debug/TypewriterKeyboard/releases)** tab (`TypewriterKeyboard-v1.2.0.apk`), or download the latest build from **Actions → Build Android APK**.

## Features
- **18 Universal Keyboard Layouts & Scripts** *(swipe Spacebar left/right to cycle, hold Spacebar to open picker, or pick in the companion app)*:
  - **Americas / Europe**: English (`QWERTY`), Spanish (`Ñ` + accents), French (`AZERTY`), German (`QWERTZ`), Portuguese (`Ç` + accents), Italian, Turkish (`Ş Ö Ç ğ ı`), Indonesian, Russian (`ЙЦУКЕН` Cyrillic)
  - **South Asia**: Hindi (`हिन्दी`), Marathi (`मराठी` + `ळ`), Bengali (`বাংলা`), Tamil (`தமிழ்`), Gujarati (`ગુજરાતી`), Punjabi (`ਪੰਜਾਬੀ` Gurmukhi), Telugu (`తెలుగు`)
  - **Middle East (RTL)**: Urdu (`اردو`), Arabic (`العربية`)
  - Non-cased scripts automatically repurpose the left Shift pill as a **Page 2 toggle** (`अ/आ`, `অ/আ`, `அ/ஆ`, `આ/અ`, `ਅ/ਆ`, `అ/ఆ`, `آ/ژ`, `َُِ`) for independent vowels, matras, harakat, and extra letters!
- **Mechanical Typewriter Visuals**: 60fps `Canvas`-rendered chrome-rimmed circular keycaps, serif legends (with crisp native shaping for Indic/Arabic/Urdu), subtle top-right hold-key hints, 19 curved comb slots, brushed steel lever rods that dip when pressed, coiled springs beneath the spacebar, red enameled backspace key, floating pop-up preview, and iOS-style home bar.
- **Long-Press Numbers, Symbols & Accents**: Hold any key for `300ms` (with a soft haptic bump) to pop up a slide-to-select strip (`1`–`0` on `Q`–`P`, `@ # $ & * - + ( )` on `A`–`L`, `% " ' : ; / ?` on `Z`–`M`, punctuation on `.`, plus native digits & vowel/matra accents on every script!).
- **Universal Auto-Correct & Full-Word Predictions**: Language-aware dictionaries across all 18 layouts (with Unicode letter & matra parsing), full-word completion, English + European accent auto-fixes (`teh` → `the`, `dont` → `don't`, `manana` → `mañana`, `fur` → `für`, `nao` → `não`, `gunaydin` → `günaydın`), auto-correct on Space, and Backspace undo.
- **36-Language Translation Bar + Auto-Detect**: Inline live translation strip with **Auto-Detect** source, RTL support, quick phrase chips, offline glossary across core languages, and opt-in **Online** mode covering 36 world languages.
- **Clipboard Manager**: Auto-captures copied text while active, pin/unpin favorites, `+ Pin Text`, delete/clear, and smart-spaced tap-to-insert.
- **iOS-Style Emoji Picker**: 8 categories, Recently Used, 6-swatch skin-tone selector, bottom `ABC` pill, and red Backspace. *(Uses Android's native system color emoji font for broad compatibility across all apps.)*
- **Synthesized Typewriter Audio & Haptics**: Pure Java PCM WAV synthesizer via `SoundPool` for zero-latency mechanical clacks, spacebar thud, backspace snap, and carriage bell *ding!*.
- **10 Color Themes + 6 Backspace Accents** + **Ghost Kaomoji & Stamps**.
- **Companion Setup & Test App**: 2-step **Enable → Switch** setup, live interactive preview keyboard, 18-language manager, 10-theme gallery, and Auto-Correct/Hints/Sound/Haptics/Levers/Pop-up/Uppercase/Key-Feel toggles.

## Install on Android
1. Download `TypewriterKeyboard-v1.2.0.apk` from Releases.
2. Open the APK on your Android phone (allow *Install unknown apps* if prompted).
3. Launch **Typewriter Keyboard**.
4. Tap **1. Enable Keyboard** and toggle **Typewriter Keyboard** ON.
5. Tap **2. Switch Keyboard** and pick **Typewriter Keyboard**.

## Build from Source
Requires JDK 17+ and Android SDK (API 35).

```bash
# Fast zero-dependency SDK build (no Maven download needed):
./build-apk.sh
# Output: TypewriterKeyboard-v1.2.0.apk
```

You can also open the folder directly in **Android Studio** using the included `build.gradle.kts` files.

## Privacy
- Clipboard history is stored **locally on your device** in private `SharedPreferences`.
- Translation runs **offline by default**. Network access (`INTERNET` permission) is only used if you explicitly toggle **Online** inside the Translate bar.
