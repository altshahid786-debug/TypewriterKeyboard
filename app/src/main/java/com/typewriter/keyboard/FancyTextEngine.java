package com.typewriter.keyboard;

import java.util.*;

/**
 * Unicode Fancy Font Transformer (for social bios/chats) + instant emoji suggestion hints.
 */
public class FancyTextEngine {

    public static final String[] STYLE_IDS = {
        "normal", "bold", "italic", "bolditalic", "mono", "circled", "script", "fullwidth"
    };
    public static final String[] STYLE_NAMES = {
        "Normal", "𝐁𝐨𝐥𝐝", "𝐼𝑡𝑎𝑙𝑖𝑐", "𝑩𝒐𝒍𝒅 𝑰𝒕", "𝙼𝚘𝚗𝚘", "Ⓒⓘⓡⓒⓛⓔ", "𝒮𝒸𝓇𝒾𝓅𝓉", "Ｆｕｌｌ"
    };

    public static String styleLabel(String id) {
        for (int i = 0; i < STYLE_IDS.length; i++) if (STYLE_IDS[i].equals(id)) return STYLE_NAMES[i];
        return "Normal";
    }

    public static String transform(String input, String style) {
        if (input == null || input.isEmpty() || style == null || "normal".equals(style)) return input;
        StringBuilder sb = new StringBuilder(input.length() * 2);
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            sb.append(mapChar(c, style));
        }
        return sb.toString();
    }

    private static String mapChar(char c, String style) {
        switch (style) {
            case "bold":
                if (c >= 'A' && c <= 'Z') return cp(0x1D400 + (c - 'A'));
                if (c >= 'a' && c <= 'z') return cp(0x1D41A + (c - 'a'));
                if (c >= '0' && c <= '9') return cp(0x1D7CE + (c - '0'));
                break;
            case "italic":
                if (c >= 'A' && c <= 'Z') return cp(0x1D434 + (c - 'A'));
                if (c == 'h') return "ℎ";
                if (c >= 'a' && c <= 'z') return cp(0x1D44E + (c - 'a'));
                break;
            case "bolditalic":
                if (c >= 'A' && c <= 'Z') return cp(0x1D468 + (c - 'A'));
                if (c >= 'a' && c <= 'z') return cp(0x1D482 + (c - 'a'));
                break;
            case "mono":
                if (c >= 'A' && c <= 'Z') return cp(0x1D670 + (c - 'A'));
                if (c >= 'a' && c <= 'z') return cp(0x1D68A + (c - 'a'));
                if (c >= '0' && c <= '9') return cp(0x1D7F6 + (c - '0'));
                break;
            case "circled":
                if (c >= 'A' && c <= 'Z') return cp(0x24B6 + (c - 'A'));
                if (c >= 'a' && c <= 'z') return cp(0x24D0 + (c - 'a'));
                if (c >= '1' && c <= '9') return cp(0x2460 + (c - '1'));
                if (c == '0') return "⓪";
                break;
            case "script":
                if (c >= 'A' && c <= 'Z') {
                    // Use standard BMP exceptions for B,E,F,H,I,L,M,R
                    switch (c) {
                        case 'B': return "ℬ"; case 'E': return "ℰ"; case 'F': return "ℱ";
                        case 'H': return "ℋ"; case 'I': return "ℐ"; case 'L': return "ℒ";
                        case 'M': return "ℳ"; case 'R': return "ℛ";
                        default: return cp(0x1D49C + (c - 'A'));
                    }
                }
                if (c >= 'a' && c <= 'z') {
                    switch (c) {
                        case 'e': return "ℯ"; case 'g': return "ℊ"; case 'o': return "ℴ";
                        default: return cp(0x1D4B6 + (c - 'a'));
                    }
                }
                break;
            case "fullwidth":
                if (c >= '!' && c <= '~') return cp(0xFF01 + (c - '!'));
                if (c == ' ') return "\u3000";
                break;
        }
        return String.valueOf(c);
    }

    private static String cp(int codePoint) {
        return new String(Character.toChars(codePoint));
    }

    // Fast emoji suggestion map keyed by lowercase English/Hinglish word
    private static final Map<String, String> EMOJI_HINTS = new HashMap<>();
    static {
        String[][] pairs = {
            {"happy","😊"}, {"glad","😊"}, {"smile","😊"}, {"smiling","😊"},
            {"love","❤️"}, {"loved","❤️"}, {"loving","❤️"}, {"heart","❤️"}, {"pyar","❤️"}, {"pyaar","❤️"},
            {"miss","🥺"}, {"please","🙏"}, {"thank","🙏"}, {"thanks","🙏"}, {"namaste","🙏"}, {"shukriya","🙏"}, {"dhanyawad","🙏"},
            {"lol","😂"}, {"haha","😂"}, {"funny","😂"}, {"laugh","😂"}, {"laughing","🤣"}, {"lmao","🤣"},
            {"fire","🔥"}, {"lit","🔥"}, {"hot","🔥"}, {"amazing","🤩"}, {"awesome","🔥"}, {"wow","😮"}, {"omg","😱"},
            {"party","🎉"}, {"celebrate","🎉"}, {"congrats","🎉"}, {"congratulations","🎉"}, {"birthday","🎂"}, {"bday","🎂"}, {"cake","🍰"},
            {"sorry","😔"}, {"sad","😢"}, {"cry","😭"}, {"crying","😭"}, {"angry","😡"}, {"mad","😠"},
            {"ok","👍"}, {"okay","👍"}, {"yes","✅"}, {"done","✅"}, {"good","👍"}, {"great","👏"}, {"nice","👌"}, {"cool","😎"},
            {"no","❌"}, {"nope","🙅"}, {"bye","👋"}, {"hello","👋"}, {"hey","👋"}, {"hi","👋"}, {"morning","☀️"}, {"night","🌙"},
            {"sleep","😴"}, {"tired","🥱"}, {"coffee","☕"}, {"tea","🫖"}, {"chai","🫖"}, {"water","💧"}, {"food","🍽️"},
            {"pizza","🍕"}, {"burger","🍔"}, {"biryani","🍛"}, {"mango","🥭"}, {"ice","🧊"}, {"chocolate","🍫"},
            {"money","💰"}, {"pay","💳"}, {"cash","💵"}, {"gift","🎁"}, {"music","🎵"}, {"song","🎶"}, {"movie","🎬"},
            {"cricket","🏏"}, {"football","⚽"}, {"game","🎮"}, {"win","🏆"}, {"winner","🏆"}, {"star","⭐"}, {"sparkle","✨"},
            {"india","🇮🇳"}, {"indian","🇮🇳"}, {"diwali","🪔"}, {"holi","🎨"}, {"eid","🌙"}, {"christmas","🎄"},
            {"car","🚗"}, {"flight","✈️"}, {"train","🚆"}, {"home","🏠"}, {"work","💼"}, {"phone","📱"}, {"call","📞"},
            {"rain","🌧️"}, {"sun","☀️"}, {"sunny","☀️"}, {"cold","🥶"}, {"dog","🐶"}, {"cat","🐱"}, {"flower","🌸"}, {"rose","🌹"},
            {"ghost","👻"}, {"boo","👻"}, {"kiss","😘"}, {"hug","🫂"}, {"family","👨‍👩‍👧"}, {"friend","🤝"}, {"friends","🫶"},
            {"idea","💡"}, {"time","⏰"}, {"late","⌛"}, {"fast","⚡"}, {"lucky","🍀"}, {"bless","🙏"}, {"blessed","🙌"},
            {"keyboard","⌨️"}, {"typewriter","⌨️"}, {"book","📚"}, {"study","📖"}, {"school","🏫"}, {"gym","💪"}, {"strong","💪"},
            {"check","✔️"}, {"warning","⚠️"}, {"danger","⚠️"}, {"stop","🛑"}, {"rocket","🚀"}, {"crown","👑"}, {"diamond","💎"}
        };
        for (String[] p : pairs) EMOJI_HINTS.put(p[0], p[1]);
    }

    public static String emojiFor(String word) {
        if (word == null || word.isEmpty()) return null;
        return EMOJI_HINTS.get(word.toLowerCase(Locale.US));
    }
}
