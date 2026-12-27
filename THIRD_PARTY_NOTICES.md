# Third-Party Notices & License Audit — Typewriter Keyboard

**Last audited:** December 27, 2026  
**Repository:** `altshahid786-debug/TypewriterKeyboard`  
**Audit scope:** Pre-release dependency & asset audit ahead of the first planned **`GPL-3.0-or-later`** release (**`v2.5.0`**).

> *Not legal advice.* This inventory records the verified upstream licenses and open items found in the repository as of `main` (after `v2.4.0`).

---

## 1. Summary Status

| Status | Meaning |
| :--- | :--- |
| ✅ **Ready** | Original work or verified `GPL-3.0-or-later`-compatible upstream license |
| ⚠️ **Attribution / Verify** | Compatible with notice requirements, or transitive/provenance details need final verification |
| 🚫 **Action Required** | Potential conflict with `GPL-3.0-or-later` and/or Commercial Edition — resolve before tagging `v2.5.0` |

---

## 2. Original Project Assets & Code

| Component | Location | Status | Notes |
| :--- | :--- | :--- | :--- |
| Android IME & companion app source (Java/Kotlin) | `app/src/main/java/com/typewriter/keyboard/` | ✅ Ready | Original code by Md Shahid |
| Launcher icons, styles, strings & IME XML | `app/src/main/res/` | ✅ Ready | Original XML vectors & resources |
| Mechanical sound effects | `SoundEngine.java` | ✅ Ready | Procedurally synthesized WAVs at runtime (no bundled audio files) |
| 12 built-in typewriter stickers | `GifEngine.java` | ✅ Ready | Procedurally rendered GIF89a at runtime (no bundled image files) |
| Emoji picker | `KeyboardDrawers.java` | ✅ Ready | Renders Android's native system emoji font (no bundled font files) |
| 27 Cinematic Dark themes | `TypewriterTheme.java` | ✅ Ready | Original names & color hex palettes; unofficial fan-inspired, zero third-party artwork/logos/affiliation |

---

## 3. Runtime & Build Dependencies

| Dependency | Version | Upstream License | GPL-3.0 Status | Notes |
| :--- | :--- | :--- | :--- | :--- |
| `com.google.ai.edge.litertlm:litertlm-android` (`google-ai-edge/LiteRT-LM`) | `0.20.0` | **Apache-2.0** | ✅ Compatible *(verify transitives)* | Top-level repository verified `Apache-2.0` (compatible with `GPL-3.0-or-later`). Inspect resolved AAR transitive `NOTICE`/license files via Gradle before tagging `v2.5.0`. |
| Android Gradle Plugin (`com.android.application`) | `9.2.1` | Build tool only | ✅ N/A (not bundled) | Used by CI / developer builds |
| Kotlin Android Plugin (`org.jetbrains.kotlin.android`) | `2.4.21` | Apache-2.0 (plugin) | ✅ Compatible | Kotlin stdlib bundled if referenced transitively |
| Gradle | `9.4.1` | Apache-2.0 (build tool) | ✅ N/A (not bundled) | Used by CI / developer builds |

---

## 4. Bundled Dictionaries (`app/src/main/assets/dict/`)

| Asset / Source | Affected Files | Verified Upstream License | Status | Required Action |
| :--- | :--- | :--- | :--- | :--- |
| **[hermitdave/FrequencyWords](https://github.com/hermitdave/FrequencyWords)** (OpenSubtitles 2018) | `ar`, `bn`, `de`, `en`, `es`, `fr`, `hi`, `id`, `it`, `pt`, `ru`, `ta`, `te`, `tr`, `ur` | **MIT** *(code only)* / **`CC BY-SA 4.0`** *(content)* | ⚠️ Attribution fixed | Previously miscredited as MIT in `README.md`/`NOTICE`; updated to **`CC BY-SA 4.0`**. Confirm attribution/ShareAlike handling for wordlists (CC BY-SA 4.0 has one-way compatibility with GPLv3 for adapted material). |
| **[first20hours/google-10000-english](https://github.com/first20hours/google-10000-english)** (Google Web Trillion Word Corpus / LDC) | Merged into `en.txt` | Mixed: LDC corpus terms, Norvig MIT contributions, US fair use; upstream explicitly warns **against commercial use** without an LDC license | 🚫 **Action Required** | Non-commercial caveats conflict with `GPL-3.0`'s commercial-use grant and any Commercial Edition. Replace `google-10000-english` words in `en.txt` with cleanly licensed sources (e.g., pure `CC BY-SA 4.0` / `Wiktionary` / `SCOWL` / original list) before tagging `v2.5.0`. |
| **[JackShannon/1000-most-common-words](https://github.com/JackShannon/1000-most-common-words)** (`1000mostcommonwords.com`) | `mr.txt` (941), `gu.txt` (891), `pa.txt` (894) | **No license (`license: null`)** | 🚫 **Action Required** | Unlicensed scraped lists cannot be redistributed under `GPL-3.0` or a Commercial Edition. Replace with verified open-licensed Marathi, Gujarati, and Punjabi wordlists before tagging `v2.5.0`. |
| `explicit_block.txt` (855 terms) | `explicit_block.txt` | Provenance not recorded in git history (`14a8515`) | ⚠️ Verify | Confirm self-authored or permissively licensed origin before tagging `v2.5.0`. |

---

## 5. External Services, API Keys, Prebuilt Binaries & Optional Models

| Item | Location | Status | Notes |
| :--- | :--- | :--- | :--- |
| **GIPHY API key** | `GifEngine.java` (default key; custom key pref exists in `Prefs.java`) | 🚫 **Action Required** | Built-in API keys in public GPL source remain visible to all users and remain subject to **GIPHY's API Terms** (not GPL). Remove or document clearly as BYO/build-time config before public GPL release / F-Droid packaging. |
| **Google Translate endpoint** | `TranslatorEngine.java` (`translate.googleapis.com/translate_a/single`) | ⚠️ Terms caveat | Unofficial web endpoint (opt-in, off by default); governed by Google's Terms of Service, not software licensing. |
| **Prebuilt APK in repo root** | `TypewriterKeyboard-v2.2.5.apk` (+ `.idsig`) | ⚠️ Cleanup recommended | Historical MIT-era (`v2.2.5`) binary tracked in `main` root alongside `GPL-3.0` `LICENSE`. Keep it on the `v2.2.5` GitHub Release and consider removing the binary from `main` in `v2.5.0`. |
| **Optional `.litertlm` AI models** | Downloaded at runtime (`files/models/`); **never** bundled in git/APK | ✅ Separate upstream terms | `Gemma 4 E2B IT`, `Qwen3 0.6B INT4/INT8` (**Apache-2.0**); `Gemma 3 270M IT` (**gated Gemma license**). Downloaded directly by users from Hugging Face. |

---

## 6. Checklist Before Tagging First GPL Release (`v2.5.0`)

- [ ] Replace `first20hours/google-10000-english` contribution in `en.txt` with cleanly licensed vocabulary.
- [ ] Replace `JackShannon/1000-most-common-words` (`mr.txt`, `gu.txt`, `pa.txt`) with explicitly licensed wordlists.
- [ ] Confirm provenance of `explicit_block.txt` (or replace with a documented clean list).
- [ ] Inspect resolved transitive licenses/notices inside `com.google.ai.edge.litertlm:litertlm-android:0.20.0`.
- [ ] Move/externalize the bundled GIPHY API key from source (or inject via build config / user setting).
- [ ] Decide whether to drop `TypewriterKeyboard-v2.2.5.apk` (and `.idsig`) from `main` root while keeping it attached to the `v2.2.5` Release.
- [ ] Ensure `hermitdave/FrequencyWords` retains `CC BY-SA 4.0` attribution in `NOTICE`, `README.md`, and (ideally) an in-app Open-Source Licenses screen.
