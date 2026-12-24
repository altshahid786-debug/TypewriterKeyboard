package com.typewriter.keyboard;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class EmojiData {
    public static class Category {
        public final String id, icon, title;
        public final List<String> items;
        public Category(String id, String icon, String title, List<String> items) {
            this.id = id; this.icon = icon; this.title = title; this.items = items;
        }
    }

    public static class SkinTone {
        public final String code, label;
        public final int hex;
        public SkinTone(String code, int hex, String label) {
            this.code = code; this.hex = hex; this.label = label;
        }
    }

    public static final List<SkinTone> SKIN_TONES = Arrays.asList(
        new SkinTone("", 0xFFF5CB5C, "Default"),
        new SkinTone("\uD83C\uDFFB", 0xFFF3D2C1, "Light"),
        new SkinTone("\uD83C\uDFFC", 0xFFE5B895, "Med-Light"),
        new SkinTone("\uD83C\uDFFD", 0xFFC68F63, "Medium"),
        new SkinTone("\uD83C\uDFFE", 0xFF996543, "Med-Dark"),
        new SkinTone("\uD83C\uDFFF", 0xFF5E3C26, "Dark")
    );

    private static final Set<String> TONE_SET = new HashSet<>(Arrays.asList(
        "👋","🤚","🖐️","✋","🖖","👌","🤌","🤏","✌️","🤞","🫰","🤟","🤘","🤙",
        "👈","👉","👆","👇","☝️","👍","👎","✊","👊","🤛","🤜","👏","🙌","🫶",
        "👐","🤲","🤝","🙏","✍️","💅","💪","👂","👃","👶","🧒","👦","👧","🧑",
        "👨","👩","🙋","💁","🙆","🙅","🤷","🤦"
    ));

    public static String applyTone(String emoji, String tone) {
        if (tone == null || tone.isEmpty() || !TONE_SET.contains(emoji)) return emoji;
        String base = emoji.endsWith("\uFE0F") ? emoji.substring(0, emoji.length() - 1) : emoji;
        return base + tone;
    }

    public static final List<Category> CATEGORIES = Arrays.asList(
        new Category("recent", "🕐", "Recently Used", Collections.emptyList()),
        new Category("smileys", "😀", "Smileys & Emotion", Arrays.asList(
            "😀","😃","😄","😁","😆","😅","🤣","😂","🙂","🙃","😉","😊","😇","🥰","😍","🤩","😘","😗","☺️","😚","😙","🥲",
            "😋","😛","😜","🤪","😝","🤑","🤗","🤭","🤫","🤔","🫡","🤐","🤨","😐","😑","😶","😏","😒","🙄","😬",
            "😌","😔","😪","🤤","😴","😷","🤒","🤕","🤢","🤮","🤧","🥵","🥶","🥴","😵","🤯","🤠","🥳","🥸","😎",
            "🤓","🧐","😕","😟","🙁","☹️","😮","😯","😲","😳","🥺","🥹","😦","😧","😨","😰","😥","😢","😭","😱",
            "😖","😣","😞","😓","😩","😫","🥱","😤","😡","😠","🤬","😈","👿","💀","☠️","💩","🤡","👻","👽","🤖"
        )),
        new Category("hands", "👋", "Hands & People", Arrays.asList(
            "👋","🤚","🖐️","✋","🖖","👌","🤌","🤏","✌️","🤞","🫰","🤟","🤘","🤙","👈","👉","👆","👇","☝️",
            "👍","👎","✊","👊","🤛","🤜","👏","🙌","🫶","👐","🤲","🤝","🙏","✍️","💅","💪","👂","👃","👀","🧠",
            "👶","🧒","👦","👧","🧑","👨","👩","🧓","👴","👵","🙋","💁","🙆","🙅","🤷","🤦","💃","🕺","🦸"
        )),
        new Category("hearts", "❤️", "Hearts & Symbols", Arrays.asList(
            "❤️","🧡","💛","💚","💙","💜","🖤","🤍","🤎","🩷","🩵","💔","❤️‍🔥","💕","💞","💓","💗","💖","💘","💝",
            "✨","⭐","🌟","💫","🔥","💥","💢","💦","💨","💯","✅","❌","⚠️","❓","❗","‼️","💤","🎵","🎶","🔔",
            "📌","📍","🔗","♻️","✔️","➕","➖","🔴","🟠","🟡","🟢","🔵","🟣","⚫","⚪"
        )),
        new Category("animals", "🐶", "Animals & Nature", Arrays.asList(
            "🐶","🐱","🐭","🐹","🐰","🦊","🐻","🐼","🐨","🐯","🦁","🐮","🐷","🐸","🐵","🙈","🙉","🙊","🐔","🐧",
            "🦆","🦅","🦉","🦇","🐺","🐴","🦄","🐝","🦋","🐌","🐞","🐢","🐍","🐙","🐬","🐳","🦈","🐘","🦒",
            "🌸","🌺","🌹","🌷","🌻","🌼","💐","🍀","🌿","🍃","🍁","🌵","🌴","🌲","🌈","☀️","🌙","☁️","❄️"
        )),
        new Category("food", "🍕", "Food & Drink", Arrays.asList(
            "🍎","🍐","🍊","🍋","🍌","🍉","🍇","🍓","🫐","🍑","🥭","🍍","🥥","🥝","🍅","🥑","🥦","🥕","🌽","🌶️",
            "🍕","🍔","🍟","🌭","🥪","🌮","🌯","🍜","🍝","🍣","🍱","🍛","🍚","🥟","🍦","🍩","🍪","🎂","🍰","🧁",
            "🍫","☕","🍵","🧋","🧃","🥤","🥛","🍺","🍻","🍷","🥂","🍸","🍹","🍾","🧊"
        )),
        new Category("travel", "⚽", "Activities & Travel", Arrays.asList(
            "⚽","🏀","🏈","⚾","🎾","🏐","🏏","🏓","🏸","🎯","🎳","🎮","🕹️","🎲","♟️","🎸","🎹","🥁","🎤","🎧",
            "🎬","🎨","🎭","🏆","🥇","🥈","🥉","🎉","🎊","🎈","🎁","🎀","🎃","🎄","🎆","🎇","🚀","✈️","🚗","🚕",
            "🚌","🚆","🚲","🛵","⛵","🗽","🗼","🏰","⛰️","🏖️","🏕️","🌍","⏰"
        )),
        new Category("objects", "💡", "Objects & Flags", Arrays.asList(
            "⌨️","💻","🖥️","📱","📲","☎️","🖨️","🖱️","💾","📷","🎥","🔋","🔌","💡","🔦","🕯️","📚","📖","📝","✏️",
            "✒️","🖊️","📎","✂️","📅","📋","💼","📦","✉️","📧","💌","🔑","🔒","🔓","🛡️","⚙️","🔧","💎","👑","🕶️",
            "🇮🇳","🇺🇸","🇬🇧","🇨🇦","🇦🇺","🇯🇵","🇰🇷","🇫🇷","🇩🇪","🇪🇸","🇮🇹","🇧🇷","🇦🇪","🇸🇬","🇳🇵","🇵🇰","🇧🇩","🇱🇰","🏁"
        ))
    );

    public static final List<String> KAOMOJIS = Arrays.asList(
        "👻 Boo!", "(｡◕‿◕｡)", "(っ˘ω˘ς )",
        "¯\\_(ツ)_/¯", "(づ｡◕‿‿◕｡)づ", "ʕ•ᴥ•ʔ",
        "(•̀ᴗ•́)و", "(¬‿¬)", "(T_T)",
        "✨(˘︶˘)✨", "(ง •̀_•́)ง", "(╯°□°)╯︵ ┻━┻"
    );

    public static final List<String> STAMPS = Arrays.asList(
        "— Sent from Typewriter",
        "★ ★ ★ ★ ★",
        "「 Classic Note 」",
        "✦ Draft #1 ✦",
        "────────────────",
        "❝ Quote of the day ❞"
    );
}
