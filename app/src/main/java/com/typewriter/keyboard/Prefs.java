package com.typewriter.keyboard;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

public class Prefs {
    public static class ClipItem {
        public final String id;
        public String text;
        public boolean pinned;
        public long timestamp;

        public ClipItem(String id, String text, boolean pinned, long timestamp) {
            this.id = id;
            this.text = text;
            this.pinned = pinned;
            this.timestamp = timestamp;
        }
    }

    public static class ExpansionItem {
        public String shortcut;
        public String expansion;

        public ExpansionItem(String shortcut, String expansion) {
            this.shortcut = shortcut;
            this.expansion = expansion;
        }
    }

    private static final Pattern PAT_URL = Pattern.compile("(?i)(https?://\\S+|www\\.\\S+)");
    private static final Pattern PAT_EMAIL = Pattern.compile("(?i)^[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}$");
    private static final Pattern PAT_PHONE = Pattern.compile("^[+]?[0-9][0-9\\s\\-().]{6,18}[0-9]$");
    private static final Pattern PAT_OTP_STANDALONE = Pattern.compile("^\\d{4,8}$");
    private static final Pattern PAT_OTP_KEYWORD = Pattern.compile("(?i)\\b(otp|one[\\s-]?time|verification\\s*code|verif(?:y|ication)|passcode|security\\s*code|2fa|auth\\s*code)\\b");
    private static final Pattern PAT_OTP_DIGITS = Pattern.compile("\\b\\d{4,8}\\b");

    private final SharedPreferences sp;

    public Prefs(Context context) {
        sp = context.getSharedPreferences("typewriter_kb_prefs", Context.MODE_PRIVATE);
        TypewriterTheme.syncCustom(this);
    }

    public String getThemeId() { return sp.getString("theme_id", "ivory"); }
    public void setThemeId(String v) { sp.edit().putString("theme_id", v).apply(); }

    public String getBsAccentId() { return sp.getString("bs_accent_id", "classic"); }
    public void setBsAccentId(String v) { sp.edit().putString("bs_accent_id", v).apply(); }

    public boolean isSoundEnabled() { return sp.getBoolean("sound_enabled", true); }
    public void setSoundEnabled(boolean v) { sp.edit().putBoolean("sound_enabled", v).apply(); }

    public boolean isHapticEnabled() { return sp.getBoolean("haptic_enabled", true); }
    public void setHapticEnabled(boolean v) { sp.edit().putBoolean("haptic_enabled", v).apply(); }

    public boolean isLeversEnabled() { return sp.getBoolean("levers_enabled", true); }
    public void setLeversEnabled(boolean v) { sp.edit().putBoolean("levers_enabled", v).apply(); }

    public boolean isPopupEnabled() { return sp.getBoolean("popup_enabled", true); }
    public void setPopupEnabled(boolean v) { sp.edit().putBoolean("popup_enabled", v).apply(); }

    public boolean isAlwaysUppercase() { return sp.getBoolean("always_uppercase", true); }
    public void setAlwaysUppercase(boolean v) { sp.edit().putBoolean("always_uppercase", v).apply(); }

    public boolean isAutoCorrectEnabled() { return sp.getBoolean("auto_correct", true); }
    public void setAutoCorrectEnabled(boolean v) { sp.edit().putBoolean("auto_correct", v).apply(); }

    public boolean isKeyHintsEnabled() { return sp.getBoolean("key_hints", true); }
    public void setKeyHintsEnabled(boolean v) { sp.edit().putBoolean("key_hints", v).apply(); }

    public String getKeyFeel() { return sp.getString("key_feel", "crisp"); }
    public void setKeyFeel(String v) { sp.edit().putString("key_feel", v).apply(); }

    public String getSrcLang() { return sp.getString("src_lang", "en"); }
    public void setSrcLang(String v) { sp.edit().putString("src_lang", v).apply(); }

    public String getTgtLang() { return sp.getString("tgt_lang", "hi"); }
    public void setTgtLang(String v) { sp.edit().putString("tgt_lang", v).apply(); }

    public String getActiveLang() { return sp.getString("active_lang", "en"); }
    public void setActiveLang(String code) {
        sp.edit().putString("active_lang", code).apply();
        // Ensure active language is always in enabled list
        List<String> enabled = getEnabledLangs();
        if (!enabled.contains(code)) {
            enabled.add(code);
            setEnabledLangs(enabled);
        }
    }

    public List<String> getEnabledLangs() {
        String raw = sp.getString("enabled_langs", "en,hi,es,fr,de,ur,ar,ru");
        List<String> out = new ArrayList<>();
        if (raw != null && !raw.isEmpty()) {
            for (String p : raw.split(",")) {
                String c = p.trim();
                if (!c.isEmpty() && !out.contains(c)) out.add(c);
            }
        }
        if (out.isEmpty()) out.add("en");
        return out;
    }

    public void setEnabledLangs(List<String> codes) {
        if (codes.isEmpty()) { codes = Arrays.asList("en"); }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < codes.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(codes.get(i));
        }
        sp.edit().putString("enabled_langs", sb.toString()).apply();
        if (!codes.contains(getActiveLang())) {
            sp.edit().putString("active_lang", codes.get(0)).apply();
        }
    }

    public void toggleEnabledLang(String code) {
        List<String> list = getEnabledLangs();
        if (list.contains(code)) {
            if (list.size() > 1) list.remove(code);
        } else {
            list.add(code);
        }
        setEnabledLangs(list);
    }

    public String cycleLang(int delta) {
        List<String> enabled = getEnabledLangs();
        if (enabled.size() <= 1) return enabled.get(0);
        int idx = enabled.indexOf(getActiveLang());
        if (idx < 0) idx = 0;
        int next = (idx + delta + enabled.size()) % enabled.size();
        String code = enabled.get(next);
        sp.edit().putString("active_lang", code).apply();
        return code;
    }

    public boolean isOnlineTranslate() { return sp.getBoolean("online_translate", false); }
    public void setOnlineTranslate(boolean v) { sp.edit().putBoolean("online_translate", v).apply(); }

    public String getSkinTone() { return sp.getString("skin_tone", ""); }
    public void setSkinTone(String v) { sp.edit().putString("skin_tone", v).apply(); }

    public String getGiphyApiKey() {
        String saved = sp.getString("giphy_api_key", "");
        return (saved == null || saved.trim().isEmpty()) ? GifEngine.DEFAULT_API_KEY : saved.trim();
    }
    public void setGiphyApiKey(String v) { sp.edit().putString("giphy_api_key", v == null ? "" : v.trim()).apply(); }

    public boolean isWhisperMode() { return sp.getBoolean("whisper_mode", true); }
    public void setWhisperMode(boolean v) { sp.edit().putBoolean("whisper_mode", v).apply(); }

    public boolean isContinuousVoice() { return sp.getBoolean("continuous_voice", true); }
    public void setContinuousVoice(boolean v) { sp.edit().putBoolean("continuous_voice", v).apply(); }

    public List<String> getUserWords(String lang) {
        String key = "user_words_" + (lang == null || lang.isEmpty() ? "en" : lang);
        String raw = sp.getString(key, null);
        List<String> out = new ArrayList<>();
        if (raw == null || raw.isEmpty()) return out;
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                String w = arr.optString(i, "").trim();
                if (!w.isEmpty()) out.add(w);
            }
        } catch (Exception ignored) {}
        return out;
    }

    public void addUserWord(String lang, String word) {
        String clean = word == null ? "" : word.trim();
        if (clean.length() < 2 || clean.length() > 32) return;
        String key = "user_words_" + (lang == null || lang.isEmpty() ? "en" : lang);
        List<String> list = getUserWords(lang);
        list.removeIf(w -> w.equalsIgnoreCase(clean));
        list.add(0, clean);
        JSONArray arr = new JSONArray();
        for (int i = 0; i < Math.min(300, list.size()); i++) arr.put(list.get(i));
        sp.edit().putString(key, arr.toString()).apply();
    }

    public void removeUserWord(String lang, String word) {
        if (word == null) return;
        String key = "user_words_" + (lang == null || lang.isEmpty() ? "en" : lang);
        List<String> list = getUserWords(lang);
        String target = word.trim();
        boolean removed = list.removeIf(w -> w.equalsIgnoreCase(target));
        if (!removed) return;
        JSONArray arr = new JSONArray();
        for (String w : list) arr.put(w);
        sp.edit().putString(key, arr.toString()).apply();
    }

    public List<String> getUserWordLangs() {
        List<String> out = new ArrayList<>();
        for (String k : sp.getAll().keySet()) {
            if (k.startsWith("user_words_")) out.add(k.substring("user_words_".length()));
        }
        Collections.sort(out);
        return out;
    }

    public void clearUserWords() {
        SharedPreferences.Editor ed = sp.edit();
        for (String k : new ArrayList<>(sp.getAll().keySet())) {
            if (k.startsWith("user_words_")) ed.remove(k);
        }
        ed.apply();
    }

    // --- v2.0.0 Flagship Settings ---
    public String getKbHeight() { return sp.getString("kb_height", "normal"); } // compact | normal | tall
    public void setKbHeight(String v) { sp.edit().putString("kb_height", v).apply(); }

    public boolean isNumberRowEnabled() { return sp.getBoolean("number_row", false); }
    public void setNumberRowEnabled(boolean v) { sp.edit().putBoolean("number_row", v).apply(); }

    public String getOneHandedMode() { return sp.getString("one_handed", "off"); } // off | left | right
    public void setOneHandedMode(String v) { sp.edit().putString("one_handed", v).apply(); }

    public boolean isSplitLandscape() { return sp.getBoolean("split_landscape", false); }
    public void setSplitLandscape(boolean v) { sp.edit().putBoolean("split_landscape", v).apply(); }

    public boolean isLandscapeFullscreen() { return sp.getBoolean("landscape_fullscreen", false); }
    public void setLandscapeFullscreen(boolean v) { sp.edit().putBoolean("landscape_fullscreen", v).apply(); }

    public String getSpacebarMode() { return sp.getString("spacebar_mode", "cursor"); } // cursor | lang
    public void setSpacebarMode(String v) { sp.edit().putString("spacebar_mode", v).apply(); }

    public boolean isDoubleSpacePeriod() { return sp.getBoolean("double_space_period", true); }
    public void setDoubleSpacePeriod(boolean v) { sp.edit().putBoolean("double_space_period", v).apply(); }

    public boolean isSmartPunctuation() { return sp.getBoolean("smart_punctuation", true); }
    public void setSmartPunctuation(boolean v) { sp.edit().putBoolean("smart_punctuation", v).apply(); }

    public boolean isGlideTypeEnabled() { return sp.getBoolean("glide_type", true); }
    public void setGlideTypeEnabled(boolean v) { sp.edit().putBoolean("glide_type", v).apply(); }

    public boolean isEmojiSuggestEnabled() { return sp.getBoolean("emoji_suggest", true); }
    public void setEmojiSuggestEnabled(boolean v) { sp.edit().putBoolean("emoji_suggest", v).apply(); }

    public String getFancyFont() { return sp.getString("fancy_font", "normal"); }
    public void setFancyFont(String v) { sp.edit().putString("fancy_font", v).apply(); }

    public String getSoundPack() { return sp.getString("sound_pack", "typewriter"); } // typewriter | blue | linear | membrane | bell
    public void setSoundPack(String v) { sp.edit().putString("sound_pack", v).apply(); }

    public String getSoundVolume() { return sp.getString("sound_volume", "med"); } // legacy low | med | high
    public void setSoundVolume(String v) {
        int pct = "low".equals(v) ? 40 : ("high".equals(v) ? 100 : 72);
        sp.edit().putString("sound_volume", v).putInt("sound_volume_pct", pct).apply();
    }

    // --- v2.8.0 Continuous Volume, Mechanical FX 2.0 & Geometry ---
    public int getSoundVolumePct() {
        if (sp.contains("sound_volume_pct")) {
            return Math.max(0, Math.min(100, sp.getInt("sound_volume_pct", 72)));
        }
        String legacy = sp.getString("sound_volume", "med");
        return "low".equals(legacy) ? 40 : ("high".equals(legacy) ? 100 : 72);
    }
    public void setSoundVolumePct(int pct) {
        int clamped = Math.max(0, Math.min(100, pct));
        String legacy = clamped <= 45 ? "low" : (clamped >= 85 ? "high" : "med");
        sp.edit().putInt("sound_volume_pct", clamped).putString("sound_volume", legacy).apply();
    }

    public boolean isSoundPitchVary() { return sp.getBoolean("sound_pitch_vary", true); }
    public void setSoundPitchVary(boolean v) { sp.edit().putBoolean("sound_pitch_vary", v).apply(); }

    public boolean isEnterBellEnabled() { return sp.getBoolean("sound_enter_bell", true); }
    public void setEnterBellEnabled(boolean v) { sp.edit().putBoolean("sound_enter_bell", v).apply(); }

    public int getHapticStrength() { return Math.max(0, Math.min(100, sp.getInt("haptic_strength", 75))); }
    public void setHapticStrength(int v) { sp.edit().putInt("haptic_strength", Math.max(0, Math.min(100, v))).apply(); }

    public int getKbHeightScale() { return Math.max(85, Math.min(130, sp.getInt("kb_height_scale", 100))); }
    public void setKbHeightScale(int pct) { sp.edit().putInt("kb_height_scale", Math.max(85, Math.min(130, pct))).apply(); }

    public int getKeyCornerRadiusDp() { return Math.max(4, Math.min(22, sp.getInt("key_corner_radius_dp", 12))); }
    public void setKeyCornerRadiusDp(int dpVal) { sp.edit().putInt("key_corner_radius_dp", Math.max(4, Math.min(22, dpVal))).apply(); }

    public int getKbBottomPadDp() { return Math.max(0, Math.min(24, sp.getInt("kb_bottom_pad_dp", 0))); }
    public void setKbBottomPadDp(int dpVal) { sp.edit().putInt("kb_bottom_pad_dp", Math.max(0, Math.min(24, dpVal))).apply(); }

    public boolean isAutoDarkTheme() { return sp.getBoolean("auto_dark_theme", false); }
    public void setAutoDarkTheme(boolean v) { sp.edit().putBoolean("auto_dark_theme", v).apply(); }

    public String getLightThemeId() { return sp.getString("light_theme_id", "ivory"); }
    public void setLightThemeId(String v) { sp.edit().putString("light_theme_id", v).apply(); }

    public String getDarkThemeId() { return sp.getString("dark_theme_id", "obsidian"); }
    public void setDarkThemeId(String v) { sp.edit().putString("dark_theme_id", v).apply(); }

    public boolean isIncognitoMode() { return sp.getBoolean("incognito_mode", false); }
    public void setIncognitoMode(boolean v) { sp.edit().putBoolean("incognito_mode", v).apply(); }

    // --- v2.1.0 Ergonomics, Clean Dictionary & Wispr-Style Hinglish Voice ---
    public String getKeyShape() { return sp.getString("key_shape", "squircle"); } // round | squircle
    public void setKeyShape(String v) { sp.edit().putString("key_shape", v).apply(); }

    public String getKeySpacing() { return sp.getString("key_spacing", "wide"); } // normal | wide
    public void setKeySpacing(String v) { sp.edit().putString("key_spacing", v).apply(); }

    public boolean isSmartTapEnabled() { return sp.getBoolean("smart_tap", true); }
    public void setSmartTapEnabled(boolean v) { sp.edit().putBoolean("smart_tap", v).apply(); }

    public boolean isBlockExplicitEnabled() { return sp.getBoolean("block_explicit", true); }
    public void setBlockExplicitEnabled(boolean v) { sp.edit().putBoolean("block_explicit", v).apply(); }

    public String getVoiceLangMode() { return sp.getString("voice_lang_mode", "hinglish"); } // hinglish | hi | en | auto
    public void setVoiceLangMode(String v) { sp.edit().putString("voice_lang_mode", v).apply(); }

    public String getVoiceStyle() { return sp.getString("voice_style", "polish"); } // polish | chat | formal | bullets
    public void setVoiceStyle(String v) { sp.edit().putString("voice_style", v).apply(); }

    public boolean isVoiceAutoPunct() { return sp.getBoolean("voice_auto_punct", true); }
    public void setVoiceAutoPunct(boolean v) { sp.edit().putBoolean("voice_auto_punct", v).apply(); }

    public boolean isVoiceCleanFillers() { return sp.getBoolean("voice_clean_fillers", true); }
    public void setVoiceCleanFillers(boolean v) { sp.edit().putBoolean("voice_clean_fillers", v).apply(); }

    /** v2.8.0: Opt-in DSP NC pipe (defaults false so OS native beamforming/NC runs reliably on every phone). */
    public boolean isVoiceDspNc() { return sp.getBoolean("voice_dsp_nc", false); }
    public void setVoiceDspNc(boolean v) { sp.edit().putBoolean("voice_dsp_nc", v).apply(); }

    public boolean isVoiceNoiseCancel() { return isVoiceDspNc(); }
    public void setVoiceNoiseCancel(boolean v) { setVoiceDspNc(v); }

    public boolean isVoiceAiPolish() { return sp.getBoolean("voice_ai_polish", false); }
    public void setVoiceAiPolish(boolean v) { sp.edit().putBoolean("voice_ai_polish", v).apply(); }

    // --- v2.3.0+ Local LiteRT-LM AI Model Settings ---
    public String getAiModelPath() { return sp.getString("ai_model_path", ""); }
    public void setAiModelPath(String v) { sp.edit().putString("ai_model_path", v == null ? "" : v).apply(); }

    public String getAiModelName() { return sp.getString("ai_model_name", ""); }
    public void setAiModelName(String v) { sp.edit().putString("ai_model_name", v == null ? "" : v).apply(); }

    public long getAiModelSizeBytes() { return sp.getLong("ai_model_size_bytes", 0L); }
    public void setAiModelSizeBytes(long v) { sp.edit().putLong("ai_model_size_bytes", Math.max(0L, v)).apply(); }

    public String getAiBackend() { return sp.getString("ai_backend", "auto"); } // auto | gpu | cpu
    public void setAiBackend(String v) {
        String clean = (v == null || v.isEmpty()) ? "auto" : v;
        sp.edit().putString("ai_backend", clean).apply();
    }

    public String getAiProfile() { return sp.getString("ai_profile", "standard"); } // standard | concise | detailed | polite | direct
    public void setAiProfile(String v) {
        String clean = (v == null || v.isEmpty()) ? "standard" : v;
        sp.edit().putString("ai_profile", clean).apply();
    }

    public int getAiIdleUnloadSec() { return sp.getInt("ai_idle_unload_sec", 120); }
    public void setAiIdleUnloadSec(int sec) { sp.edit().putInt("ai_idle_unload_sec", Math.max(15, sec)).apply(); }

    public void clearAiModel() {
        sp.edit()
            .remove("ai_model_path")
            .remove("ai_model_name")
            .remove("ai_model_size_bytes")
            .apply();
    }

    public List<String> getSnippets() {
        String raw = sp.getString("snippets_json", null);
        if (raw == null || raw.isEmpty()) {
            return new ArrayList<>(Arrays.asList(
                "On my way! Be there soon.",
                "Thanks a lot, really appreciate it! 🙏",
                "Can I call you back in 10 minutes?",
                "Please share your location 📍",
                "Best regards,\n",
                "Good morning! Have a great day ahead ☀️"
            ));
        }
        List<String> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                String s = arr.optString(i, "");
                if (!s.isEmpty()) out.add(s);
            }
        } catch (Exception ignored) {}
        return out;
    }

    public void saveSnippets(List<String> list) {
        JSONArray arr = new JSONArray();
        for (int i = 0; i < Math.min(40, list.size()); i++) arr.put(list.get(i));
        sp.edit().putString("snippets_json", arr.toString()).apply();
    }

    public void addSnippet(String text) {
        String clean = text == null ? "" : text.trim();
        if (clean.isEmpty()) return;
        List<String> list = getSnippets();
        list.remove(clean);
        list.add(0, clean);
        saveSnippets(list);
    }

    public TypewriterTheme getTheme() { return TypewriterTheme.byId(getThemeId()); }
    public TypewriterTheme.BackspaceAccent getBsAccent() { return TypewriterTheme.bsById(getBsAccentId()); }

    public List<ClipItem> getClips() {
        String raw = sp.getString("clips_json", null);
        if (raw == null || raw.isEmpty()) {
            long now = System.currentTimeMillis();
            return new ArrayList<>(Arrays.asList(
                new ClipItem("seed_1", "On my way! Be there in 10 mins.", true, now - 3600000),
                new ClipItem("seed_2", "Thanks so much, really appreciate it! ✨", false, now - 1800000),
                new ClipItem("seed_3", "hello@typewriter.studio", true, now - 900000)
            ));
        }
        List<ClipItem> list = new ArrayList<>();
        int expDays = getClipExpiryDays();
        long cutoff = expDays > 0 ? (System.currentTimeMillis() - expDays * 86_400_000L) : 0L;
        boolean pruned = false;
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                String t = o.optString("text", "");
                boolean pinned = o.optBoolean("pinned", false);
                long ts = o.optLong("ts", 0L);
                if (!t.isEmpty()) {
                    if (!pinned && cutoff > 0L && ts > 0L && ts < cutoff) {
                        pruned = true;
                        continue;
                    }
                    list.add(new ClipItem(
                        o.optString("id", "c_" + i),
                        t,
                        pinned,
                        ts
                    ));
                }
            }
        } catch (Exception ignored) {}
        if (pruned) saveClips(list);
        return list;
    }

    public void saveClips(List<ClipItem> clips) {
        JSONArray arr = new JSONArray();
        int limit = Math.min(80, clips.size());
        for (int i = 0; i < limit; i++) {
            ClipItem item = clips.get(i);
            try {
                JSONObject o = new JSONObject();
                o.put("id", item.id);
                o.put("text", item.text);
                o.put("pinned", item.pinned);
                o.put("ts", item.timestamp);
                arr.put(o);
            } catch (Exception ignored) {}
        }
        sp.edit().putString("clips_json", arr.toString()).apply();
    }

    public void addClip(String text, boolean pinned) {
        String clean = text == null ? "" : text.trim();
        if (clean.isEmpty()) return;
        if (!pinned && isClipSkipOtp() && isLikelyOtp(clean)) return;
        List<ClipItem> list = getClips();
        boolean found = false;
        for (ClipItem item : list) {
            if (item.text.equals(clean)) {
                item.timestamp = System.currentTimeMillis();
                if (pinned) item.pinned = true;
                found = true;
                break;
            }
        }
        if (!found) {
            list.add(0, new ClipItem("c_" + System.currentTimeMillis(), clean, pinned, System.currentTimeMillis()));
        }
        Collections.sort(list, new Comparator<ClipItem>() {
            @Override public int compare(ClipItem a, ClipItem b) {
                if (a.pinned != b.pinned) return a.pinned ? -1 : 1;
                return Long.compare(b.timestamp, a.timestamp);
            }
        });
        saveClips(list);
    }

    public void updateClipText(String id, String newText) {
        String clean = newText == null ? "" : newText.trim();
        if (id == null || clean.isEmpty()) return;
        List<ClipItem> list = getClips();
        for (ClipItem item : list) {
            if (item.id.equals(id)) {
                item.text = clean;
                item.timestamp = System.currentTimeMillis();
                break;
            }
        }
        saveClips(list);
    }

    // --- v2.6.0 Clipboard 2.0: Privacy, Expiry & Auto-Categorization ---
    public boolean isClipSkipOtp() { return sp.getBoolean("clip_skip_otp", true); }
    public void setClipSkipOtp(boolean v) { sp.edit().putBoolean("clip_skip_otp", v).apply(); }

    public int getClipExpiryDays() { return sp.getInt("clip_expiry_days", 7); } // 0 = never
    public void setClipExpiryDays(int days) { sp.edit().putInt("clip_expiry_days", Math.max(0, days)).apply(); }

    public static boolean isLikelyOtp(String text) {
        if (text == null) return false;
        String t = text.trim();
        if (t.isEmpty() || t.length() > 160) return false;
        if (PAT_OTP_STANDALONE.matcher(t).matches()) return true;
        return PAT_OTP_KEYWORD.matcher(t).find() && PAT_OTP_DIGITS.matcher(t).find();
    }

    /** Returns one of: "link", "email", "phone", "code", "note". */
    public static String classifyClip(String text) {
        if (text == null) return "note";
        String t = text.trim();
        if (PAT_EMAIL.matcher(t).matches()) return "email";
        if (PAT_URL.matcher(t).find()) return "link";
        if (PAT_PHONE.matcher(t).matches()) return "phone";
        if (t.contains("{") && t.contains("}")
            || t.contains("function ") || t.contains("def ")
            || t.contains("class ") || t.contains("SELECT ")
            || t.contains("=>") || t.contains(";\n")
            || t.contains("import ") || t.contains("public ")) {
            return "code";
        }
        return "note";
    }

    // --- v2.6.0 Text Expansion Shortcuts ---
    public boolean isTextExpandEnabled() { return sp.getBoolean("text_expand_enabled", true); }
    public void setTextExpandEnabled(boolean v) { sp.edit().putBoolean("text_expand_enabled", v).apply(); }

    public List<ExpansionItem> getTextExpansions() {
        String raw = sp.getString("text_expansions_json", null);
        if (raw == null || raw.isEmpty()) {
            return new ArrayList<>(Arrays.asList(
                new ExpansionItem("ty", "Thank you!"),
                new ExpansionItem("omw", "On my way!"),
                new ExpansionItem("brb", "Be right back!"),
                new ExpansionItem("gm", "Good morning!"),
                new ExpansionItem("gn", "Good night!"),
                new ExpansionItem("td", "{date}"),
                new ExpansionItem("tm", "{time}"),
                new ExpansionItem("now", "{datetime}")
            ));
        }
        List<ExpansionItem> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                String sc = o.optString("s", "").trim();
                String ex = o.optString("e", "");
                if (!sc.isEmpty() && !ex.isEmpty()) out.add(new ExpansionItem(sc, ex));
            }
        } catch (Exception ignored) {}
        return out;
    }

    public void saveTextExpansions(List<ExpansionItem> list) {
        JSONArray arr = new JSONArray();
        int limit = Math.min(120, list.size());
        for (int i = 0; i < limit; i++) {
            ExpansionItem item = list.get(i);
            String sc = item.shortcut == null ? "" : item.shortcut.trim();
            String ex = item.expansion == null ? "" : item.expansion;
            if (sc.isEmpty() || ex.isEmpty()) continue;
            try {
                JSONObject o = new JSONObject();
                o.put("s", sc);
                o.put("e", ex);
                arr.put(o);
            } catch (Exception ignored) {}
        }
        sp.edit().putString("text_expansions_json", arr.toString()).apply();
    }

    public String findExpansion(String token) {
        if (!isTextExpandEnabled() || token == null || token.isEmpty()) return null;
        for (ExpansionItem item : getTextExpansions()) {
            if (item.shortcut.equalsIgnoreCase(token)) {
                return resolveExpansionVars(item.expansion);
            }
        }
        return null;
    }

    public static String resolveExpansionVars(String template) {
        if (template == null || !template.contains("{")) return template;
        Date now = new Date();
        String out = template;
        if (out.contains("{date}")) {
            out = out.replace("{date}", new SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(now));
        }
        if (out.contains("{time}")) {
            out = out.replace("{time}", new SimpleDateFormat("HH:mm", Locale.getDefault()).format(now));
        }
        if (out.contains("{datetime}")) {
            out = out.replace("{datetime}", new SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(now));
        }
        if (out.contains("{iso}")) {
            out = out.replace("{iso}", new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(now));
        }
        return out;
    }

    // --- v2.6.0 Custom Theme Creator Slot ---
    public String getCustomThemeName() { return sp.getString("custom_theme_name", "My Custom"); }
    public String getCustomThemeBg() { return sp.getString("custom_theme_bg", "#141821"); }
    public String getCustomThemeKey() { return sp.getString("custom_theme_key", "#2A3242"); }
    public String getCustomThemeAccent() { return sp.getString("custom_theme_accent", "#38BDF8"); }

    public void setCustomTheme(String name, String bgHex, String keyHex, String accentHex) {
        sp.edit()
            .putString("custom_theme_name", (name == null || name.trim().isEmpty()) ? "My Custom" : name.trim())
            .putString("custom_theme_bg", bgHex)
            .putString("custom_theme_key", keyHex)
            .putString("custom_theme_accent", accentHex)
            .putString("theme_id", "custom")
            .apply();
        TypewriterTheme.syncCustom(this);
    }

    // --- v2.6.0 Local Backup & Restore (Excludes API keys & local model paths) ---
    public String exportBackupJson() {
        try {
            JSONObject root = new JSONObject();
            root.put("format", "typewriter_keyboard_backup");
            root.put("version", 1);
            root.put("exportedAt", System.currentTimeMillis());

            JSONObject settings = new JSONObject();
            Map<String, ?> all = sp.getAll();
            for (Map.Entry<String, ?> e : all.entrySet()) {
                String k = e.getKey();
                if (k.equals("giphy_api_key") || k.equals("ai_model_path")
                    || k.equals("ai_model_name") || k.equals("ai_model_size_bytes")
                    || k.equals("clips_json")) {
                    continue;
                }
                settings.put(k, e.getValue());
            }
            root.put("settings", settings);

            JSONArray pinnedClips = new JSONArray();
            for (ClipItem item : getClips()) {
                if (!item.pinned) continue;
                JSONObject o = new JSONObject();
                o.put("id", item.id);
                o.put("text", item.text);
                o.put("pinned", true);
                o.put("ts", item.timestamp);
                pinnedClips.put(o);
            }
            root.put("pinnedClips", pinnedClips);
            return root.toString(2);
        } catch (Exception e) {
            return "{}";
        }
    }

    /** Imports backup JSON; returns summary string like "34 settings, 4 pinned clips, 2 dicts". */
    public String importBackupJson(String jsonStr) throws Exception {
        JSONObject root = new JSONObject(jsonStr);
        if (!"typewriter_keyboard_backup".equals(root.optString("format", ""))) {
            throw new IllegalArgumentException("Not a valid Typewriter Keyboard backup file.");
        }
        SharedPreferences.Editor ed = sp.edit();
        int settingCount = 0;
        int dictCount = 0;
        JSONObject settings = root.optJSONObject("settings");
        if (settings != null) {
            Iterator<String> keys = settings.keys();
            while (keys.hasNext()) {
                String k = keys.next();
                if (k.equals("giphy_api_key") || k.equals("ai_model_path")
                    || k.equals("ai_model_name") || k.equals("ai_model_size_bytes")) {
                    continue;
                }
                Object val = settings.opt(k);
                if (val instanceof Boolean) ed.putBoolean(k, (Boolean) val);
                else if (val instanceof Integer) ed.putInt(k, (Integer) val);
                else if (val instanceof Long) ed.putLong(k, (Long) val);
                else if (val instanceof Number) ed.putLong(k, ((Number) val).longValue());
                else if (val instanceof String) ed.putString(k, (String) val);
                settingCount++;
                if (k.startsWith("user_words_")) dictCount++;
            }
        }
        ed.apply();

        int pinnedImported = 0;
        JSONArray pinnedClips = root.optJSONArray("pinnedClips");
        if (pinnedClips != null) {
            List<ClipItem> existing = getClips();
            for (int i = 0; i < pinnedClips.length(); i++) {
                JSONObject o = pinnedClips.optJSONObject(i);
                if (o == null) continue;
                String t = o.optString("text", "").trim();
                if (t.isEmpty()) continue;
                boolean dup = false;
                for (ClipItem c : existing) {
                    if (c.text.equals(t)) {
                        c.pinned = true;
                        dup = true;
                        break;
                    }
                }
                if (!dup) {
                    existing.add(0, new ClipItem(
                        o.optString("id", "c_b_" + i + "_" + System.currentTimeMillis()),
                        t, true, o.optLong("ts", System.currentTimeMillis())));
                }
                pinnedImported++;
            }
            saveClips(existing);
        }
        TypewriterTheme.syncCustom(this);
        for (String lang : getUserWordLangs()) {
            PredictionEngine.refreshUserWords(this, lang);
        }
        return settingCount + " settings, " + pinnedImported + " pinned clips, " + dictCount + " dict(s)";
    }

    public List<String> getRecentEmojis() {
        String raw = sp.getString("recent_emojis", null);
        if (raw == null || raw.isEmpty()) {
            return new ArrayList<>(Arrays.asList("😀","😂","❤️","🔥","✨","👍","🙏","😍","🎉","😭","😊","🥰","💯","🤩","🙌","👻"));
        }
        List<String> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) out.add(arr.getString(i));
        } catch (Exception ignored) {}
        if (out.isEmpty()) out.addAll(Arrays.asList("😀","😂","❤️","🔥","✨","👍"));
        return out;
    }

    public void recordRecentEmoji(String emoji) {
        List<String> list = getRecentEmojis();
        list.remove(emoji);
        list.add(0, emoji);
        JSONArray arr = new JSONArray();
        for (int i = 0; i < Math.min(24, list.size()); i++) arr.put(list.get(i));
        sp.edit().putString("recent_emojis", arr.toString()).apply();
    }
}
