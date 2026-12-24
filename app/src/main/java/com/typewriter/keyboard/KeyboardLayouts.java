package com.typewriter.keyboard;

import java.util.*;

/**
 * Universal keyboard layout catalog supporting 18 world languages & scripts:
 * Latin (QWERTY/AZERTY/QWERTZ + accents), Cyrillic, Devanagari (Hindi/Marathi),
 * Bengali, Tamil, Gujarati, Punjabi (Gurmukhi), Telugu, Urdu (RTL), and Arabic (RTL).
 *
 * Non-cased scripts use the left Shift pill as a Page 2 toggle for extra letters,
 * independent vowels, matras, diacritics, and script numerals!
 */
public class KeyboardLayouts {

    public static class Layout {
        public final String code;
        public final String name;
        public final String nativeName;
        public final String shortCode;
        public final boolean isRtl;
        public final boolean isCased;      // true = uppercase/lowercase Shift; false = Page 1/Page 2 script toggle
        public final boolean useSerif;     // true = vintage serif for Latin/Cyrillic; false = crisp system font for Indic/Arabic
        public final String page2Label;    // label shown on left pill for non-cased scripts (e.g. "अ/आ")
        public final String[] p1r1, p1r2, p1r3;
        public final String[] p2r1, p2r2, p2r3;
        public final String periodChar;    // ".", "।", "۔"
        public final Map<String, String[]> longPress;

        public Layout(
                String code, String name, String nativeName, String shortCode,
                boolean isRtl, boolean isCased, boolean useSerif, String page2Label,
                String[] p1r1, String[] p1r2, String[] p1r3,
                String[] p2r1, String[] p2r2, String[] p2r3,
                String periodChar, Map<String, String[]> longPress
        ) {
            this.code = code; this.name = name; this.nativeName = nativeName; this.shortCode = shortCode;
            this.isRtl = isRtl; this.isCased = isCased; this.useSerif = useSerif; this.page2Label = page2Label;
            this.p1r1 = p1r1; this.p1r2 = p1r2; this.p1r3 = p1r3;
            this.p2r1 = p2r1; this.p2r2 = p2r2; this.p2r3 = p2r3;
            this.periodChar = periodChar; this.longPress = longPress;
        }
    }

    private static Map<String, String[]> baseLatinLp() {
        Map<String, String[]> m = new HashMap<>();
        m.put("q", new String[]{"1", "¹", "½"});
        m.put("w", new String[]{"2", "²"});
        m.put("e", new String[]{"3", "è", "é", "ê", "ë", "ē"});
        m.put("r", new String[]{"4", "₹"});
        m.put("t", new String[]{"5", "™"});
        m.put("y", new String[]{"6", "¥", "ý"});
        m.put("u", new String[]{"7", "ù", "ú", "û", "ü"});
        m.put("i", new String[]{"8", "ì", "í", "î", "ï", "ı"});
        m.put("o", new String[]{"9", "ò", "ó", "ô", "ö", "õ", "ø"});
        m.put("p", new String[]{"0", "°"});
        m.put("a", new String[]{"@", "à", "á", "â", "ä", "ã", "å"});
        m.put("s", new String[]{"#", "ß", "ś", "š", "ş"});
        m.put("d", new String[]{"$", "₹", "€", "£"});
        m.put("f", new String[]{"&", "_"});
        m.put("g", new String[]{"*", "ğ", "^"});
        m.put("h", new String[]{"-", "_", "—"});
        m.put("j", new String[]{"+", "=", "±"});
        m.put("k", new String[]{"(", "[", "{"});
        m.put("l", new String[]{")", "]", "}"});
        m.put("z", new String[]{"%", "ž", "ź"});
        m.put("x", new String[]{"\"", "«", "»"});
        m.put("c", new String[]{"'", "ç", "č", "©"});
        m.put("v", new String[]{":", "|"});
        m.put("b", new String[]{";", "•"});
        m.put("n", new String[]{"/", "\\", "ñ", "ń"});
        m.put("m", new String[]{"?", "!", "¿", "¡"});
        m.put(".", new String[]{",", "?", "!", "@", "/", "-", "'", ":"});
        return m;
    }

    private static Map<String, String[]> withOverrides(Map<String, String[]> base, String... pairs) {
        Map<String, String[]> m = new HashMap<>(base);
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            m.put(pairs[i], pairs[i + 1].split(","));
        }
        return m;
    }

    private static Map<String, String[]> digitsLp(String[] keys, String[] digits, String... extraPairs) {
        Map<String, String[]> m = new HashMap<>();
        for (int i = 0; i < keys.length && i < digits.length; i++) {
            m.put(keys[i], new String[]{digits[i]});
        }
        for (int i = 0; i + 1 < extraPairs.length; i += 2) {
            m.put(extraPairs[i], extraPairs[i + 1].split(","));
        }
        return m;
    }

    public static final List<Layout> ALL = new ArrayList<>();
    private static final Map<String, Layout> BY_CODE = new HashMap<>();

    static {
        Map<String, String[]> enLp = baseLatinLp();
        String[] qwR1 = {"q","w","e","r","t","y","u","i","o","p"};
        String[] qwR2 = {"a","s","d","f","g","h","j","k","l"};
        String[] qwR3 = {"z","x","c","v","b","n","m"};

        // 1. English (QWERTY)
        add(new Layout("en", "English", "English", "EN", false, true, true, "⇧",
            qwR1, qwR2, qwR3, qwR1, qwR2, qwR3, ".", enLp));

        // 2. Spanish (Español — QWERTY + Ñ)
        add(new Layout("es", "Spanish", "Español", "ES", false, true, true, "⇧",
            qwR1,
            new String[]{"a","s","d","f","g","h","j","k","l","ñ"},
            qwR3,
            qwR1,
            new String[]{"a","s","d","f","g","h","j","k","l","ñ"},
            qwR3,
            ".",
            withOverrides(enLp,
                "a", "á,@,à,ä", "e", "é,3,è,ë", "i", "í,8,ì,ï",
                "o", "ó,9,ò,ö", "u", "ú,ü,7,ù", "n", "ñ,/,\\",
                "m", "¿,?,¡,!", ".", ",,?,!,¿,¡,@,-")));

        // 3. French (Français — AZERTY)
        add(new Layout("fr", "French", "Français", "FR", false, true, true, "⇧",
            new String[]{"a","z","e","r","t","y","u","i","o","p"},
            new String[]{"q","s","d","f","g","h","j","k","l","m"},
            new String[]{"w","x","c","v","b","n","'"},
            new String[]{"a","z","e","r","t","y","u","i","o","p"},
            new String[]{"q","s","d","f","g","h","j","k","l","m"},
            new String[]{"w","x","c","v","b","n","'"},
            ".",
            withOverrides(enLp,
                "a", "à,â,@,ä,æ", "e", "é,è,ê,ë,3", "i", "î,ï,8",
                "o", "ô,œ,9,ö", "u", "ù,û,ü,7", "c", "ç,',©",
                "x", "«,»\",\"", ".", ",,?,!,:,;,€")));

        // 4. German (Deutsch — QWERTZ)
        add(new Layout("de", "German", "Deutsch", "DE", false, true, true, "⇧",
            new String[]{"q","w","e","r","t","z","u","i","o","p"},
            new String[]{"a","s","d","f","g","h","j","k","l"},
            new String[]{"y","x","c","v","b","n","m"},
            new String[]{"q","w","e","r","t","z","u","i","o","p"},
            new String[]{"a","s","d","f","g","h","j","k","l"},
            new String[]{"y","x","c","v","b","n","m"},
            ".",
            withOverrides(enLp,
                "a", "ä,@,á,à", "o", "ö,9,ó,ò", "u", "ü,7,ú,ù",
                "s", "ß,#,ś", "e", "€,3,é,è", "z", "6,ž")));

        // 5. Portuguese (Português)
        add(new Layout("pt", "Portuguese", "Português", "PT", false, true, true, "⇧",
            qwR1,
            new String[]{"a","s","d","f","g","h","j","k","l","ç"},
            qwR3,
            qwR1,
            new String[]{"a","s","d","f","g","h","j","k","l","ç"},
            qwR3,
            ".",
            withOverrides(enLp,
                "a", "ã,á,â,à,@", "e", "é,ê,3,è", "i", "í,8,ì",
                "o", "õ,ó,ô,9", "u", "ú,ü,7", "c", "ç,',©")));

        // 6. Italian (Italiano)
        add(new Layout("it", "Italian", "Italiano", "IT", false, true, true, "⇧",
            qwR1, qwR2, qwR3, qwR1, qwR2, qwR3, ".",
            withOverrides(enLp,
                "a", "à,á,@", "e", "è,é,3", "i", "ì,í,8",
                "o", "ò,ó,9", "u", "ù,ú,7")));

        // 7. Turkish (Türkçe)
        add(new Layout("tr", "Turkish", "Türkçe", "TR", false, true, true, "⇧",
            qwR1,
            new String[]{"a","s","d","f","g","h","j","k","l","ş"},
            new String[]{"z","x","c","v","b","n","m","ö","ç"},
            qwR1,
            new String[]{"a","s","d","f","g","h","j","k","l","ş"},
            new String[]{"z","x","c","v","b","n","m","ö","ç"},
            ".",
            withOverrides(enLp,
                "g", "ğ,*", "i", "ı,İ,8", "o", "ö,9", "u", "ü,7",
                "s", "ş,#", "c", "ç,'", "t", "₺,5")));

        // 8. Indonesian (Bahasa Indonesia)
        add(new Layout("id", "Indonesian", "Indonesia", "ID", false, true, true, "⇧",
            qwR1, qwR2, qwR3, qwR1, qwR2, qwR3, ".", enLp));

        // 9. Russian (Русский — ЙЦУКЕН)
        String[] ruR1 = {"й","ц","у","к","е","н","г","ш","щ","з","х"};
        String[] ruR2 = {"ф","ы","в","а","п","р","о","л","д","ж","э"};
        String[] ruR3 = {"я","ч","с","м","и","т","ь","б","ю"};
        add(new Layout("ru", "Russian", "Русский", "RU", false, true, true, "⇧",
            ruR1, ruR2, ruR3, ruR1, ruR2, ruR3, ".",
            digitsLp(
                new String[]{"й","ц","у","к","е","н","г","ш","щ","з"},
                new String[]{"1","2","3","4","5","6","7","8","9","0"},
                "е", "ё,4", "ь", "ъ", "х", "ъ,-", ".", ",,?,!,:,;,₽")));

        // 10. Hindi (हिन्दी — Devanagari)
        String[] hi1R1 = {"क","ख","ग","घ","च","छ","ज","झ","ट","ठ"};
        String[] hi1R2 = {"त","थ","द","ध","न","प","फ","ब","भ","म"};
        String[] hi1R3 = {"य","र","ल","व","श","ष","स","ह"};
        String[] hi2R1 = {"अ","आ","इ","ई","उ","ऊ","ऋ","ए","ऐ","ओ"};
        String[] hi2R2 = {"ा","ि","ी","ु","ू","ृ","े","ै","ो","ौ"};
        String[] hi2R3 = {"औ","अं","ं","ः","ँ","्","़","ड"};
        add(new Layout("hi", "Hindi", "हिन्दी", "HI", false, false, false, "अ/आ",
            hi1R1, hi1R2, hi1R3, hi2R1, hi2R2, hi2R3, "।",
            digitsLp(hi1R1, new String[]{"१","२","३","४","५","६","७","८","९","०"},
                "क", "१,1,क़,क्ष", "ख", "२,2,ख़", "ग", "३,3,ग़,ज्ञ", "ज", "७,7,ज़,ज्ञ",
                "ट", "९,9,ड,ढ,ण", "ड", "ढ,ड़,ढ़,ण", "त", "ा,त्र", "थ", "ि", "द", "ी",
                "न", "ु,ण", "प", "ू", "फ", "े,फ़", "ब", "ै", "भ", "ो", "म", "ौ",
                "श", "ं,श्र", "स", "्,ः,ँ", "ह", "।,?,!", "।", ".,?,!,,")));

        // 11. Marathi (मराठी — Devanagari + ळ)
        add(new Layout("mr", "Marathi", "मराठी", "MR", false, false, false, "अ/आ",
            hi1R1, hi1R2,
            new String[]{"य","र","ल","ळ","व","श","स","ह"},
            hi2R1, hi2R2,
            new String[]{"औ","ण","ं","ः","ँ","्","ड","ढ"},
            "।",
            digitsLp(hi1R1, new String[]{"१","२","३","४","५","६","७","८","९","०"},
                "ल", "ळ,क्ष", "न", "ण,ु", "त", "ा,त्र", "स", "्,ष,ः", "।", ".,?,!,,")));

        // 12. Bengali (বাংলা)
        String[] bn1R1 = {"ক","খ","গ","ঘ","চ","ছ","জ","ঝ","ট","ঠ"};
        String[] bn1R2 = {"ত","থ","দ","ধ","ন","প","ফ","ব","ভ","ম"};
        String[] bn1R3 = {"য","র","ল","শ","ষ","স","হ","ড"};
        String[] bn2R1 = {"অ","আ","ই","ঈ","উ","ঊ","ঋ","এ","ঐ","ও"};
        String[] bn2R2 = {"া","ি","ী","ু","ূ","ৃ","ে","ৈ","ো","ৌ"};
        String[] bn2R3 = {"ঔ","ং","ঃ","ঁ","্","ড়","ঢ়","য়"};
        add(new Layout("bn", "Bengali", "বাংলা", "BN", false, false, false, "অ/আ",
            bn1R1, bn1R2, bn1R3, bn2R1, bn2R2, bn2R3, "।",
            digitsLp(bn1R1, new String[]{"১","২","৩","৪","৫","৬","৭","৮","৯","০"},
                "ড", "ঢ,ণ,ড়,ঢ়", "য", "য়,ৎ", "ত", "া,ৎ", "।", ".,?,!,,")));

        // 13. Tamil (தமிழ்)
        String[] ta1R1 = {"க","ங","ச","ஞ","ட","ண","த","ந","ப","ம"};
        String[] ta1R2 = {"ய","ர","ல","வ","ழ","ள","ற","ன","ஜ","ஷ"};
        String[] ta1R3 = {"ஸ","ஹ","ா","ி","ீ","ு","ூ","்"};
        String[] ta2R1 = {"அ","ஆ","இ","ஈ","உ","ஊ","எ","ஏ","ஐ","ஒ"};
        String[] ta2R2 = {"ஓ","ஔ","ஃ","ெ","ே","ை","ொ","ோ","ௌ","்"};
        String[] ta2R3 = {"ஸ்ரீ","க்ஷ","ா","ி","ீ","ு","ூ","₹"};
        add(new Layout("ta", "Tamil", "தமிழ்", "TA", false, false, false, "அ/ஆ",
            ta1R1, ta1R2, ta1R3, ta2R1, ta2R2, ta2R3, ".",
            digitsLp(ta1R1, new String[]{"1","2","3","4","5","6","7","8","9","0"},
                ".", ",,?,!,@,/,-")));

        // 14. Gujarati (ગુજરાતી)
        String[] gu1R1 = {"ક","ખ","ગ","ઘ","ચ","છ","જ","ઝ","ટ","ઠ"};
        String[] gu1R2 = {"ત","થ","દ","ધ","ન","પ","ફ","બ","ભ","મ"};
        String[] gu1R3 = {"ય","ર","લ","ળ","વ","શ","સ","હ"};
        String[] gu2R1 = {"અ","આ","ઇ","ઈ","ઉ","ઊ","ઋ","એ","ઐ","ઓ"};
        String[] gu2R2 = {"ા","િ","ી","ુ","ૂ","ૃ","ે","ૈ","ો","ૌ"};
        String[] gu2R3 = {"ઔ","ં","ઃ","ઁ","્","ડ","ઢ","ણ"};
        add(new Layout("gu", "Gujarati", "ગુજરાતી", "GU", false, false, false, "અ/આ",
            gu1R1, gu1R2, gu1R3, gu2R1, gu2R2, gu2R3, ".",
            digitsLp(gu1R1, new String[]{"૧","૨","૩","૪","૫","૬","૭","૮","૯","૦"},
                "સ", "ષ,્,ં", ".", ",,?,!,@,/,-")));

        // 15. Punjabi (ਪੰਜਾਬੀ — Gurmukhi)
        String[] pa1R1 = {"ਕ","ਖ","ਗ","ਘ","ਚ","ਛ","ਜ","ਝ","ਟ","ਠ"};
        String[] pa1R2 = {"ਤ","ਥ","ਦ","ਧ","ਨ","ਪ","ਫ","ਬ","ਭ","ਮ"};
        String[] pa1R3 = {"ਯ","ਰ","ਲ","ਵ","ਸ਼","ਸ","ਹ","ੜ"};
        String[] pa2R1 = {"ਅ","ਆ","ਇ","ਈ","ਉ","ਊ","ਏ","ਐ","ਓ","ਔ"};
        String[] pa2R2 = {"ਾ","ਿ","ੀ","ੁ","ੂ","ੇ","ੈ","ੋ","ੌ","੍"};
        String[] pa2R3 = {"ੰ","ੱ","ਂ","ਃ","ਡ","ਢ","ਣ","ਫ਼"};
        add(new Layout("pa", "Punjabi", "ਪੰਜਾਬੀ", "PA", false, false, false, "ਅ/ਆ",
            pa1R1, pa1R2, pa1R3, pa2R1, pa2R2, pa2R3, "।",
            digitsLp(pa1R1, new String[]{"੧","੨","੩","੪","੫","੬","੭","੮","੯","੦"},
                "।", ".,?,!,,")));

        // 16. Telugu (తెలుగు)
        String[] te1R1 = {"క","ఖ","గ","ఘ","చ","ఛ","జ","ఝ","ట","ఠ"};
        String[] te1R2 = {"త","థ","ద","ధ","న","ప","ఫ","బ","భ","మ"};
        String[] te1R3 = {"య","ర","ల","ళ","వ","శ","స","హ"};
        String[] te2R1 = {"అ","ఆ","ఇ","ఈ","ఉ","ఊ","ఎ","ఏ","ఐ","ఒ"};
        String[] te2R2 = {"ా","ి","ీ","ు","ూ","ె","ే","ై","ొ","ో"};
        String[] te2R3 = {"ఓ","ఔ","ౌ","ం","ః","్","డ","ణ"};
        add(new Layout("te", "Telugu", "తెలుగు", "TE", false, false, false, "అ/ఆ",
            te1R1, te1R2, te1R3, te2R1, te2R2, te2R3, ".",
            digitsLp(te1R1, new String[]{"1","2","3","4","5","6","7","8","9","0"},
                ".", ",,?,!,@,/,-")));

        // 17. Urdu (اردو — RTL)
        String[] ur1R1 = {"ق","و","ع","ر","ت","ے","ء","ی","ہ","پ"};
        String[] ur1R2 = {"ا","س","د","ف","گ","ح","ج","ک","ل","م"};
        String[] ur1R3 = {"ز","ش","چ","ط","ب","ن","ڑ","ڈ","ٹ"};
        String[] ur2R1 = {"آ","ذ","ص","ض","ظ","غ","خ","ث","ژ","ں"};
        String[] ur2R2 = {"ۃ","ؤ","ئ","ھ","َ","ِ","ُ","ّ","ْ","ٰ"};
        String[] ur2R3 = {"۔","،","؟","؛","!","\"","'",":"};
        add(new Layout("ur", "Urdu", "اردو", "UR", true, false, false, "آ/ژ",
            ur1R1, ur1R2, ur1R3, ur2R1, ur2R2, ur2R3, "۔",
            digitsLp(ur1R1, new String[]{"۱","۲","۳","۴","۵","۶","۷","۸","۹","۰"},
                "ا", "آ,أ,إ", "ت", "ٹ,ث,ۃ", "د", "ڈ,ذ", "ر", "ڑ,ژ", "س", "ص,ش",
                "ز", "ذ,ض,ظ,ژ", "ہ", "ھ,ۃ", "ک", "خ,گ", "ن", "ں", "ی", "ئ,ے",
                "۔", ".,،,؟,!,؛")));

        // 18. Arabic (العربية — RTL)
        String[] ar1R1 = {"ض","ص","ث","ق","ف","غ","ع","ه","خ","ح","ج"};
        String[] ar1R2 = {"ش","س","ي","ب","ل","ا","ت","ن","م","ك"};
        String[] ar1R3 = {"ئ","ء","ؤ","ر","ى","ة","و","ز","ظ"};
        String[] ar2R1 = {"د","ذ","ط","أ","إ","آ","لأ","لإ","لآ","ْ"};
        String[] ar2R2 = {"َ","ً","ُ","ٌ","ِ","ٍ","ّ","ـ","«","»"};
        String[] ar2R3 = {"،","؛","؟","!","\"","'",":","/"};
        add(new Layout("ar", "Arabic", "العربية", "AR", true, false, false, "َُِ",
            ar1R1, ar1R2, ar1R3, ar2R1, ar2R2, ar2R3, ".",
            digitsLp(new String[]{"ض","ص","ث","ق","ف","غ","ع","ه","خ","ح"},
                new String[]{"١","٢","٣","٤","٥","٦","٧","٨","٩","٠"},
                "ا", "أ,إ,آ,ٱ", "ل", "لا,لأ,لإ,لآ", "ه", "ة", "و", "ؤ", "ي", "ى,ئ",
                ".", "،,؟,!,؛,:")));
    }

    private static void add(Layout l) {
        ALL.add(l);
        BY_CODE.put(l.code, l);
    }

    public static Layout byCode(String code) {
        Layout l = BY_CODE.get(code);
        return l != null ? l : ALL.get(0);
    }
}
