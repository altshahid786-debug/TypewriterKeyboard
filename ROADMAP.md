# Typewriter Keyboard — The Ultimate Feature Expansion Roadmap

**Project:** Typewriter Keyboard  
**Platform:** Android  
**Development direction:** Customisation, Productivity, Intelligence, Accessibility and Performance

> Everything listed below is a **planned direction, proposed improvement, or future development task**, not a statement of currently available functionality. For what is already shipped today, see [README.md](README.md). For the pre-`v2.5.0` `GPL-3.0-or-later` audit checklist, see [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

---

## Current Baseline (`v2.4.0`) vs. Roadmap

| Area | Already in `v2.4.0` | Planned Next (Below) |
| :--- | :--- | :--- |
| **Themes & Appearance** | 53 themes (26 Classic + 27 Cinematic Dark), 12 backspace accents, Auto-Dark match | Custom Theme Creator, HEX/RGB/HSL/wheel picker, gradients, per-key styling, Background Image Studio, theme import/export |
| **Sound & Haptics** | 5 synthesized switch packs, 3 volume levels, 3 haptic feel depths | Custom sound pack import, randomized variations, per-key haptics, optional mechanical animations |
| **Typing & Cursor** | Spacebar cursor scrubbing, 2D Cursor D-Pad, SHARK² Glide, auto-contractions/punctuation | Text expansion shortcuts, full Personal Dictionary editor/import/export, sentence delete, multilingual Glide |
| **Clipboard & Tools** | 40-item history, pin/unpin, 6 starter snippets, basic Calculator, NumPad, Symbols, Fonts, Kaomoji | Clipboard 2.0 (search, folders, edit, expiry, OTP/password exclusion, URL/email/code detection), scientific calc, Date/Time insert, Emoji search |
| **On-Device AI** | LiteRT-LM `0.20.0`, one-tap HF downloader (Pause/Resume), BYO picker, 9 actions + custom prompt, Voice Polish | AI Profiles, Custom AI Actions, AI Translation, RAM/device compatibility checker, model switching |
| **Layout & Toolbar** | Height/spacing/shape presets, top number row, One-Handed, Split Landscape, fixed toolbar + `✨ AI` | Reorderable/customizable toolbar, Floating & Compact keyboards, granular width/radius/margin controls |
| **Ecosystem & Privacy** | Incognito Mode, password-field pause, explicit filter, `PRIVACY.md` | High-contrast & screen-reader accessibility, local/encrypted backup & restore, Typewriter Labs, GPL audit cleanup (`THIRD_PARTY_NOTICES.md`) |

---

## 1. Vision

Transform Typewriter Keyboard into a complete, highly customisable Android keyboard ecosystem.

The goal is to deliver:
- A beautiful and distinctive typing experience.
- Extensive visual customisation.
- Advanced productivity tools.
- Powerful offline and online AI capabilities.
- Intelligent typing assistance.
- Smooth performance on low-end and high-end Android devices.
- Privacy-first functionality.
- An ecosystem where users can customise almost everything.

Every feature should be optional, lightweight and designed with usability in mind.

---

## 2. Advanced Theme Engine

The theme engine should become one of the biggest selling points of Typewriter Keyboard.

### 2.1 Custom Theme Creator
Allow users to create themes from scratch.

Customisable elements:
- Keyboard background.
- Individual key background.
- Special key background.
- Text colour.
- Secondary character colour.
- Key borders.
- Key shadows.
- Key corner radius.
- Key spacing.
- Key transparency.
- Toolbar background.
- Toolbar icon colours.
- Popup key colours.
- Suggestion strip colours.
- Spacebar appearance.
- Enter and backspace colours.

Include a live preview while editing.

### 2.2 Advanced Colour Customisation
Add a complete colour picker with:
- HEX input.
- RGB controls.
- HSL controls.
- Colour wheel.
- Gradient backgrounds.
- Transparency slider.
- Custom colour palettes.
- Recently used colours.
- Favourite colours.

Allow independent colour configuration for every keyboard component.

### 2.3 Gradient Themes
Support:
- Linear gradients.
- Radial gradients.
- Multi-colour gradients.
- Animated gradients (optional).
- Gradient direction controls.
- Custom gradient stops.

### 2.4 Material and Modern Themes
Introduce themes inspired by different visual design philosophies.

Suggested themes:
1. Material You.
2. Material Dark.
3. AMOLED Black.
4. Minimal White.
5. Glassmorphism.
6. Neumorphism.
7. Cyberpunk.
8. Synthwave.
9. Retro Terminal.
10. Minimalist Grey.
11. Midnight Blue.
12. Ocean Blue.
13. Forest Green.
14. Sunset Orange.
15. Rose Gold.
16. Lavender Dream.
17. Cherry Blossom.
18. Arctic Frost.
19. Carbon Fibre.
20. Titanium.

### 2.5 Typewriter Collection
Preserve the original identity of the application with additional mechanical themes.

Suggested designs:
- Classic Vintage.
- Antique Brass.
- Royal Typewriter.
- Midnight Typewriter.
- Industrial Steel.
- Mechanical Purple.
- Emerald Machine.
- Burgundy Leather.
- Ivory Keys.
- Retro Office.
- Steampunk.
- Old Library.

### 2.6 Per-Key Customisation
Allow users to customise individual keys.

Features:
- Different colours for individual keys.
- Individual key transparency.
- Custom borders.
- Custom shadows.
- Different shapes.
- Custom key labels.
- Special key highlighting.

Allow saving and sharing individual theme configurations.

---

## 3. Background and Appearance Studio

Give users more freedom over the keyboard's overall appearance.

Features:
- Custom image backgrounds.
- Gallery image selection.
- Built-in background collection.
- Background blur.
- Background opacity.
- Background brightness.
- Background saturation.
- Background tint.
- Background positioning.
- Background scaling.
- Optional animated backgrounds.

Add a dedicated wallpaper-to-keyboard feature that automatically generates complementary key and text colours from an image.

---

## 4. Mechanical Typing Experience

The typewriter identity should be more than visual decoration.

### 4.1 Sound Engine
Introduce an advanced typing sound system.

Include:
- Classic mechanical typewriter.
- Modern mechanical keyboard.
- Soft mechanical switches.
- Vintage office typewriter.
- Silent typing.
- Custom sound packs.
- Individual sound profiles.
- Adjustable sound volume.
- Randomised mechanical key sounds.
- Different sounds for spacebar, enter and backspace.

Allow users to import their own legally usable sound packs.

### 4.2 Haptic Engine
Customise:
- Keypress vibration.
- Spacebar vibration.
- Backspace vibration.
- Enter vibration.
- Long-press vibration.
- Vibration intensity.
- Haptic duration.

Provide presets for light, medium and strong feedback.

### 4.3 Mechanical Animation
Optional visual effects:
- Animated key depression.
- Mechanical spring movement.
- Subtle key bounce.
- Typewriter carriage movement.
- Special enter-key animation.
- Mechanical key-release animation.

All animations must be performance-conscious and independently configurable.

---

## 5. Advanced Typing Features

### 5.1 Cursor Control
- Swipe on spacebar to move the cursor.
- Long-press spacebar for cursor mode.
- Selection mode.
- Word-level navigation.
- Beginning and end of text shortcuts.
- Improved text editing gestures.

### 5.2 Gesture Typing
Continue improving swipe typing.
- Continuous finger movement across keys.
- Word prediction.
- Multilingual gesture recognition.
- Personalised gesture dictionary.
- Adjustable gesture sensitivity.

### 5.3 Text Expansion
Allow users to create custom shortcuts.

Examples:

| Shortcut | Expanded text |
| :--- | :--- |
| `@@` | Personal email |
| `addr` | Saved address |
| `ty` | Thank you! |
| `sig` | Custom signature |

Additional capabilities:
- Multiple expansion profiles.
- Date and time variables.
- Custom templates.
- Import and export shortcuts.

### 5.4 Personal Dictionary
- Add custom words.
- Remove unwanted suggestions.
- Import dictionaries.
- Export dictionaries.
- Learn frequently typed words.
- Support names and technical terminology.

### 5.5 Advanced Editing
- Undo and redo where supported.
- Select all.
- Copy and paste shortcuts.
- Delete previous word.
- Delete previous sentence.
- Text selection gestures.
- Quick punctuation insertion.

---

## 6. Clipboard Manager 2.0

Expand clipboard functionality into a complete productivity system.

Features:
- Search clipboard history.
- Pin unlimited important entries.
- Create clipboard folders.
- Organise snippets into categories.
- Favourite entries.
- Edit saved snippets.
- Duplicate detection.
- Automatic clipboard categorisation.
- Quick insertion.
- Clipboard backup and restoration.
- Custom expiration periods.

Additional intelligence:
- Automatically identify URLs.
- Recognise email addresses.
- Recognise phone numbers.
- Detect OTP-like content.
- Identify addresses.
- Identify copied code snippets.

Privacy:
- Automatically exclude sensitive clipboard content where possible (including Android 13+ `EXTRA_IS_SENSITIVE` and password-field copies).
- Never retain passwords or OTPs unnecessarily.
- Provide manual deletion.
- Provide automatic expiration settings.

---

## 7. AI Assistant Expansion

Build upon the existing local AI implementation and LiteRT-LM integration.

The AI assistant should support offline functionality wherever technically possible.

### 7.1 Writing Tools
- Fix grammar.
- Rewrite text.
- Professional writing.
- Friendly writing.
- Simplify text.
- Complete sentences.
- Expand paragraphs.
- Summarise text.
- Change writing tone.
- Improve clarity.
- Correct punctuation.
- Generate replies.

### 7.2 AI Translation
- Translate selected text.
- Translate typed messages.
- Detect source language automatically.
- Support offline translation models where available.
- Preserve formatting.
- Allow custom translation instructions.

### 7.3 AI Profiles
Allow users to create personalised AI behaviour profiles.

Examples:
- **Professional Mode** — Formal and polished responses.
- **Casual Mode** — Natural and conversational responses.
- **Academic Mode** — Structured and academically appropriate writing.
- **Creative Mode** — Expressive and imaginative writing.
- **Custom Mode** — User-defined instructions.

### 7.4 Custom AI Actions
Allow users to create their own AI commands.

Each action should support:
- Custom name.
- Custom icon.
- Custom instructions.
- Preferred model.
- Output behaviour.
- Optional system prompt.

### 7.5 AI Model Manager
Introduce a dedicated model management interface.

Features:
- Download supported models.
- Remove downloaded models.
- Display model size.
- Display model information.
- Show download progress.
- Check device compatibility.
- Model availability status.
- CPU/GPU selection where supported.
- Memory usage information.
- Model switching.
- Model loading and unloading.

Support both online and offline AI providers through clearly separated integrations. Never download or load a model without user consent.

---

## 8. Toolbar Customisation

Make the toolbar completely configurable.

Allow users to:
- Add tools.
- Remove tools.
- Reorder tools.
- Change icons.
- Change toolbar height.
- Change toolbar background.
- Change icon size.
- Enable or disable separators.

Potential toolbar tools:
- Calculator.
- AI assistant.
- Clipboard.
- Translation.
- GIF.
- Emoji.
- Voice typing.
- Text expansion.
- Symbols.
- Calendar.
- Date and time.
- Custom shortcuts.

Add a favourites section for frequently used tools.

---

## 9. Built-in Productivity Tools

### 9.1 Calculator
- Basic calculations.
- Scientific calculations.
- Inline calculation results.
- Quick insertion into text.

### 9.2 Date and Time
Quickly insert:
- Current date.
- Current time.
- Full date and time.
- Custom date formats.
- Relative date shortcuts.

### 9.3 Symbol Library
- Mathematical symbols.
- Currency symbols.
- Scientific symbols.
- Arrows.
- Special characters.
- Unicode symbols.
- Custom symbol collections.

### 9.4 Emoji Improvements
- Emoji search.
- Recently used emojis.
- Emoji favourites.
- Emoji categories.
- Kaomoji.
- Text-based emoticons.

---

## 10. Layout and Keyboard Customisation

Allow complete control over keyboard geometry.

Settings:
- Keyboard height.
- Keyboard width.
- Key height.
- Key width.
- Key spacing.
- Keyboard margins.
- Corner radius.
- Number row visibility.
- Number row height.
- Bottom row layout.
- Toolbar height.

Additional layouts:
- One-handed left.
- One-handed right.
- Floating keyboard.
- Compact keyboard.
- Split keyboard where supported.
- Custom key arrangements.

---

## 11. Language and Multilingual Improvements

- Additional language layouts.
- Multiple active languages.
- Quick language switching.
- Automatic language detection.
- Multilingual dictionary.
- Language-specific punctuation.
- Custom language layouts.
- Personalised suggestions for each language.

Preserve existing language support and avoid breaking existing layouts.

---

## 12. Accessibility

Accessibility must be treated as a core feature.

Include:
- High-contrast themes.
- Adjustable key sizes.
- Larger text.
- Reduced animation mode.
- Adjustable haptic feedback.
- Clear visual feedback.
- Colour-blind-friendly palettes.
- Screen reader compatibility.
- Accessibility-aware keyboard navigation.

---

## 13. Privacy and Security

Typewriter Keyboard should follow a privacy-first approach.

Requirements:
- No unnecessary collection of typed text.
- No unnecessary analytics.
- Local processing whenever possible.
- Transparent online AI usage.
- Clear model download permissions.
- Secure storage for personal dictionaries and settings.
- Clipboard privacy controls.
- Sensitive-field awareness.
- No unnecessary network permissions.

Users should always understand which features require an internet connection.

---

## 14. Backup and Restoration

Implement a complete settings backup system.

Back up:
- Themes.
- Custom colour palettes.
- Keyboard layouts.
- Personal dictionaries.
- Text expansions.
- Clipboard snippets.
- AI profiles.
- Custom toolbar arrangements.
- User preferences.

Support:
- Local backup.
- Restore from file.
- Export configurations.
- Import configurations.
- Optional encrypted backups.

Sensitive information and API credentials should never be included in ordinary backups without explicit protection and consent.

---

## 15. Performance Optimisation

Performance should remain a priority throughout development.

Requirements:
- Fast keyboard startup.
- Low idle memory usage.
- Efficient rendering.
- Minimal unnecessary background processing.
- Efficient theme loading.
- Smooth animations.
- Optimised clipboard storage.
- Controlled AI memory usage.
- Graceful handling of low-memory devices.
- Avoid unnecessary battery consumption.

All optional features should be independently disableable.

---

## 16. Experimental Features: Typewriter Labs

Create a dedicated experimental section.

Potential experiments:
- New AI models.
- New visual effects.
- Experimental gestures.
- New keyboard layouts.
- Advanced prediction systems.
- Animated mechanical keyboards.
- New AI workflows.
- Community-requested features.

Each experiment should be independently enabled or disabled. Clearly label experimental features and provide a way to return to stable behaviour.

---

## 17. Suggested Theme Colour Palettes

These are proposed colour directions for future built-in themes (all palettes intended to be editable once Theme Creator ships).

| Theme | Primary | Secondary | Accent |
| :--- | :--- | :--- | :--- |
| Midnight Purple | `#171321` | `#302347` | `#B69AFF` |
| Emerald Machine | `#10241C` | `#244D3A` | `#64DDA0` |
| Arctic Frost | `#172633` | `#29465B` | `#8DDCFF` |
| Rose Gold | `#35232D` | `#65424F` | `#E6A6B9` |
| Cyberpunk | `#130F24` | `#35205C` | `#FF4FD8` |
| Classic Ivory | `#E8DDC6` | `#B9A889` | `#654F39` |
| Obsidian | `#090909` | `#202020` | `#B7B7B7` |
| Ocean Blue | `#10243B` | `#1C4265` | `#5CBFFF` |
| Burgundy | `#30151E` | `#582733` | `#D9899B` |
| Titanium | `#25292D` | `#41474D` | `#AFC2D1` |
| Forest | `#14251C` | `#294B35` | `#91C79B` |
| Sunset | `#38201E` | `#743C35` | `#FFA66E` |

---

## 18. Suggested Development Priorities

### Pre-`v2.5.0` Licensing & Privacy Foundation
- Complete the dictionary/asset audit items in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) before cutting the first `GPL-3.0-or-later` release (`v2.5.0`).
- Respect Android 13+ `EXTRA_IS_SENSITIVE` and password-field clipboard exclusions.

### Priority 1: Essential Improvements
- Advanced cursor control.
- Text expansion.
- Clipboard search.
- Personal dictionary.
- Theme creator.
- Custom colour picker.
- Keyboard geometry controls.

### Priority 2: Advanced Customisation
- Per-key styling.
- Gradient backgrounds.
- Background image studio.
- Mechanical sound engine.
- Advanced haptics.
- Floating keyboard.
- Custom toolbar arrangements.

### Priority 3: Intelligence
- AI profiles.
- Custom AI actions.
- AI translation.
- AI model manager.
- Contextual writing assistance.
- Improved multilingual prediction.

### Priority 4: Ecosystem
- Theme import and export.
- Backup and restoration.
- Custom sound packs.
- Community themes.
- Typewriter Labs.
- Accessibility improvements.

---

## 19. Development Guidelines

Every new feature must follow these principles:
1. Do not compromise existing functionality.
2. Maintain compatibility with existing Android versions supported by the application.
3. Keep the application lightweight.
4. Avoid unnecessary dependencies.
5. Prefer native Android implementations.
6. Ensure offline functionality wherever possible.
7. Make experimental features optional.
8. Maintain a consistent UI design language.
9. Avoid excessive background services.
10. Test on devices with limited RAM.
11. Keep settings organised and understandable.
12. Do not introduce features merely for the sake of increasing the feature count.

---

## 20. Final Goal

Typewriter Keyboard should combine:
- The personality of a vintage typewriter.
- The flexibility of a modern custom keyboard.
- The productivity of an advanced text editor.
- The intelligence of an AI writing assistant.
- The privacy of an offline-first application.

The experience should be beautiful, fast, practical and accessible.

The objective is not simply to build another Android keyboard. It is to build a keyboard that users can truly make their own.

**Typewriter Keyboard: Your words. Your style. Your keyboard.**

---

*Planned by Md Shahid.*
