# Typewriter Keyboard (Android APK)

A real system-wide Android `InputMethodService` keyboard styled after a vintage mechanical typewriter — featuring double-rimmed chrome circular keycaps, curved comb slots, animated steel lever arms, coiled helical spacebar springs, a vivid red enameled backspace key, synthesized mechanical clack audio, a built-in Clipboard manager, an iOS-style Emoji picker, 13-language live translation, Ghost kaomoji stickers, and **10 full color themes**.

## Download APK
Grab the ready-to-install APK from the **[Releases](https://github.com/altshahid786-debug/TypewriterKeyboard/releases)** tab (`TypewriterKeyboard-v1.1.0.apk`), or download the latest build from **Actions → Build Android APK**.

## Features
- **Mechanical Typewriter Visuals**: 60fps `Canvas`-rendered chrome-rimmed circular keys, serif legends, subtle top-right number/symbol hints, 19 curved comb slots, brushed steel lever rods that dip when pressed, coiled springs beneath the spacebar that compress on `Space`, signature red enameled backspace key, floating key pop-up preview, and iOS-style home indicator bar.
- **Long-Press Numbers, Symbols & Accents**: Press & hold any letter key (`Q`–`P` for `1`–`0`, `A`–`L` for `@ # $ & * - + ( )`, `Z`–`M` for `% " ' : ; / ?`, and `.` for `, ? ! @ / - ' :`) to pop up a slide-to-select alternate bar with vowel accents (`é`, `ü`, `ñ`, `₹`, etc.). Release immediately to insert the primary symbol/number or slide across options!
- **Auto-Correct & Full-Word Predictions**: 1,000+ word frequency dictionary with synchronous word-buffer tracking (zero lag in WhatsApp/Instagram/Chrome), full-word prefix completion, contraction/typo autocorrect (`teh` → `the`, `dont` → `don't`, `becuase` → `because`, `keybord` → `keyboard`, `im` → `I'm`), Damerau-Levenshtein typo matching, highlighted primary suggestion chip, **auto-correct on Space**, and **Backspace undo** right after auto-correction.
- **Synthesized Typewriter Audio & Haptics**: Pure Java PCM WAV synthesizer via `SoundPool` for zero-latency mechanical clacks, spacebar thud, backspace snap, and a vintage brass carriage-bell *ding!* on Enter.
- **Clipboard Manager**: Automatically captures text copied anywhere on your device while active, supports pinning/unpinning favorites, `+ Pin Text`, deletion, clearing unpinned items, and smart-spaced tap-to-insert.
- **iOS-Style Emoji Picker**: 8 categories (`Recently Used`, `Smileys`, `Hands & People`, `Hearts`, `Animals`, `Food`, `Travel`, `Objects & Flags`), 6-swatch skin-tone selector, bottom `ABC` pill, and red Backspace. *(Uses Android's native system color emoji font for broad app compatibility across WhatsApp, Instagram, SMS, etc.)*
- **13-Language Translation Bar**: Inline live translation strip above the keys supporting English, Hindi, Urdu (RTL), Spanish, French, German, Arabic (RTL), Japanese, Korean, Portuguese, Italian, Russian, and Chinese. Works **offline by default** with an optional opt-in **Online** toggle for full-sentence translation.
- **10 Color Themes + 6 Backspace Accents**:
  Classic Ivory · Midnight Obsidian · Vintage Brass · Rose Gold Blush · Matcha Sage · Royal Navy · Cyber Cyan · Lavender Frost · Terracotta Clay · Forest Emerald — plus Classic Red, Cobalt Blue, Emerald, Amber Gold, Berry Rose, and Graphite backspace overrides.
- **Ghost Kaomoji & Stamps**: Cute/spooky kaomoji, vintage text stamps, and a 🔔 bell test button.
- **Companion Setup & Test App**: 2-step **Enable → Switch** keyboard onboarding, live preview keyboard, test notepad with Copy/Clear, theme gallery, and Auto-Correct/Hints/Sound/Haptics/Levers/Pop-up/Uppercase/Key-Feel controls.

## Install on Android
1. Download `TypewriterKeyboard-v1.1.0.apk` from Releases.
2. Open the APK on your Android phone (allow *Install unknown apps* if prompted).
3. Launch **Typewriter Keyboard**.
4. Tap **1. Enable Keyboard** and toggle **Typewriter Keyboard** ON.
5. Tap **2. Switch Keyboard** and pick **Typewriter Keyboard**.

## Build from Source
Requires JDK 17+ and Android SDK (API 35).

```bash
# Fast zero-dependency SDK build (no Maven download needed):
./build-apk.sh
# Output: TypewriterKeyboard-v1.1.0.apk
```

You can also open the folder directly in **Android Studio** using the included `build.gradle.kts` files.

## Privacy
- Clipboard history is stored **locally on your device** in private `SharedPreferences`.
- Translation runs **offline by default**. Network access (`INTERNET` permission) is only used if you explicitly toggle **Online** inside the Translate bar.
