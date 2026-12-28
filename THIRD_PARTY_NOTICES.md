# Third-Party Notices & License Audit — Typewriter Keyboard

**Last audited:** December 28, 2026 (`v2.5.0`)  
**Repository:** `altshahid786-debug/TypewriterKeyboard`  
**Audit scope:** First **`GPL-3.0-or-later`** release (**`v2.5.0`**).

> *Not legal advice.* This inventory documents every bundled component, dictionary source, dependency, and external service in **`v2.5.0`**.

---

## 1. Original Project Assets & Code

| Component | Location | Status | Notes |
| :--- | :--- | :--- | :--- |
| Android IME & companion app source (Java/Kotlin) | `app/src/main/java/com/typewriter/keyboard/` | ✅ `GPL-3.0-or-later` | Original code by Md Shahid (`v1.0.0–v2.4.0` remain MIT) |
| Launcher icons, styles, strings & IME XML | `app/src/main/res/` | ✅ `GPL-3.0-or-later` | Original XML vectors & resources |
| Mechanical sound effects | `SoundEngine.java` | ✅ `GPL-3.0-or-later` | Procedurally synthesized WAVs at runtime (no bundled audio files) |
| 12 built-in typewriter stickers | `GifEngine.java` | ✅ `GPL-3.0-or-later` | Procedurally rendered GIF89a at runtime (no bundled image files) |
| Emoji picker | `KeyboardDrawers.java` | ✅ Platform font | Uses Android's native system emoji font (no bundled font files) |
| 27 Cinematic Dark themes | `TypewriterTheme.java` | ✅ Original palettes | Original names & color hex palettes; unofficial fan-inspired, zero third-party artwork/logos/affiliation |

---

## 2. Runtime & Build Dependencies

| Dependency | Version | Upstream License | GPL-3.0 Compatibility |
| :--- | :--- | :--- | :--- |
| `com.google.ai.edge.litertlm:litertlm-android` (`google-ai-edge/LiteRT-LM`) | `0.20.0` | **Apache-2.0** | ✅ Compatible with `GPL-3.0-or-later` *(CI logs full `debugRuntimeClasspath` dependency tree for ongoing verification)* |
| Android Gradle Plugin (`com.android.application`) | `9.2.1` | Build tool only | ✅ Not bundled in APK |
| Kotlin Android Plugin (`org.jetbrains.kotlin.android`) | `2.4.21` | Apache-2.0 | ✅ Compatible |
| Gradle | `9.4.1` | Apache-2.0 (build tool) | ✅ Not bundled in APK |

---

## 3. Bundled Offline Dictionaries (`449,146` clean words, `app/src/main/assets/dict/`)

All `first20hours/google-10000-english` (LDC non-commercial caveat) and `JackShannon/1000-most-common-words` (`license: null`) entries flagged in the pre-`v2.5.0` audit have been **completely removed and replaced**.

| Source | Affected Files | Word Counts | License | Status |
| :--- | :--- | :--- | :--- | :--- |
| **[hermitdave/FrequencyWords](https://github.com/hermitdave/FrequencyWords)** (OpenSubtitles 2018) | `ar`, `bn`, `de`, `en` *(rebuilt from `en_full.txt`)*, `es`, `fr`, `hi`, `id`, `it`, `pt`, `ru`, `ta`, `te`, `tr`, `ur` | `389,147` words across 15 files (`en`: `80,000` incl. original contractions & Roman Hinglish) | **`CC BY-SA 4.0`** *(content)* / MIT *(generator code)* | ✅ Clean (`CC BY-SA 4.0` attributed in `NOTICE`, `README.md`, and in-app **Settings → Open-Source Licenses**) |
| **Wikimedia Foundation Wikipedia Dumps** (`2026-12` `pages-articles`) | `mr.txt`, `gu.txt`, `pa.txt` | `mr`: `19,999`, `gu`: `20,000`, `pa`: `20,000` (`59,999` words) | **`CC BY-SA 4.0`** | ✅ Clean (replaced unlicensed `JackShannon` lists; `20×` larger vocab) |
| `explicit_block.txt` | `explicit_block.txt` | `855` filter terms | Project-maintained safety blocklist | ⚠️ Verify/document upstream origin if any external list is later merged |

---

## 4. External Services, API Keys & Optional Models

| Item | Location | Status | Notes |
| :--- | :--- | :--- | :--- |
| **GIPHY API key** | `GifEngine.java` (default key; user override pref `giphy_api_key`) | ⚠️ Service ToS caveat | Hardcoded key remains visible in public source and is governed by **GIPHY's API Terms**, not GPLv3. Kept in-app so out-of-the-box GIF search works without asking users for a key; third-party forks should register their own GIPHY key. |
| **Google Translate endpoint** | `TranslatorEngine.java` (`translate.googleapis.com/translate_a/single`) | ⚠️ Terms caveat | Opt-in (off by default); governed by Google's Terms of Service, not software licensing. |
| **Optional `.litertlm` AI models** | Downloaded at runtime (`files/models/`); **never** bundled in git/APK | ✅ Separate upstream terms | `Gemma 4 E2B IT`, `Qwen3 0.6B INT4/INT8` (**Apache-2.0**); `Gemma 3 270M IT` (**gated Gemma terms**). |

---

## 5. Pre-`v2.5.0` Checklist Status

- [x] Replace `first20hours/google-10000-english` contribution in `en.txt` with `FrequencyWords 2018` (`CC BY-SA 4.0`) + original contractions/Hinglish.
- [x] Replace `JackShannon/1000-most-common-words` (`mr.txt`, `gu.txt`, `pa.txt`) with official Wikimedia Foundation Wikipedia dumps (`CC BY-SA 4.0`, `~20k` words each).
- [x] Credit `hermitdave/FrequencyWords` accurately as `CC BY-SA 4.0` (content) across `NOTICE`, `README.md`, and in-app **Settings → Open-Source Licenses & Notices**.
- [x] Remove prebuilt `TypewriterKeyboard-v2.2.5.apk` (+ `.idsig`) from `main` root (kept permanently on `v2.2.5` tag/Release for rollback).
- [x] Exclude password-field & Android 13+ `EXTRA_IS_SENSITIVE` clipboard copies and disable `android:allowBackup="false"`.
- [x] Log resolved `debugRuntimeClasspath` dependency tree inside GitHub Actions CI.
- [ ] Optional future improvement: inject GIPHY key via build-time secret/config if packaging for F-Droid, and continue reviewing `explicit_block.txt` provenance & resolved native `.so` notices inside `litertlm-android`.
