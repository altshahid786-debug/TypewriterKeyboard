package com.typewriter.keyboard;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class Prefs {
    public static class ClipItem {
        public final String id;
        public final String text;
        public boolean pinned;
        public long timestamp;

        public ClipItem(String id, String text, boolean pinned, long timestamp) {
            this.id = id;
            this.text = text;
            this.pinned = pinned;
            this.timestamp = timestamp;
        }
    }

    private final SharedPreferences sp;

    public Prefs(Context context) {
        sp = context.getSharedPreferences("typewriter_kb_prefs", Context.MODE_PRIVATE);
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
        if (clean.length() < 3 || clean.length() > 32) return;
        String key = "user_words_" + (lang == null || lang.isEmpty() ? "en" : lang);
        List<String> list = getUserWords(lang);
        list.removeIf(w -> w.equalsIgnoreCase(clean));
        list.add(0, clean);
        JSONArray arr = new JSONArray();
        for (int i = 0; i < Math.min(300, list.size()); i++) arr.put(list.get(i));
        sp.edit().putString(key, arr.toString()).apply();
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

    public String getSoundVolume() { return sp.getString("sound_volume", "med"); } // low | med | high
    public void setSoundVolume(String v) { sp.edit().putString("sound_volume", v).apply(); }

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

    // --- v2.3.0-ai Experimental Local LiteRT-LM Model Settings ---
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

    public int getAiIdleUnloadSec() { return sp.getInt("ai_idle_unload_sec", 60); }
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
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                String t = o.optString("text", "");
                if (!t.isEmpty()) {
                    list.add(new ClipItem(
                        o.optString("id", "c_" + i),
                        t,
                        o.optBoolean("pinned", false),
                        o.optLong("ts", 0L)
                    ));
                }
            }
        } catch (Exception ignored) {}
        return list;
    }

    public void saveClips(List<ClipItem> clips) {
        JSONArray arr = new JSONArray();
        int limit = Math.min(40, clips.size());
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
