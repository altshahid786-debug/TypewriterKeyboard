package com.typewriter.keyboard;

import org.json.JSONArray;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Universal Translator Engine supporting 36+ world languages + Auto-Detect!
 * Works offline by default using curated multi-language phrases & glossary;
 * when Online mode is toggled ON, translates full sentences across all 36 languages.
 */
public class TranslatorEngine {
    public static class LangItem {
        public final String code, label;
        public final boolean isRtl;
        public LangItem(String code, String label, boolean isRtl) {
            this.code = code; this.label = label; this.isRtl = isRtl;
        }
    }

    public interface Callback {
        void onResult(String translated, boolean usedOnline);
    }

    public static final List<LangItem> SOURCE_LANGUAGES = new ArrayList<>();
    public static final List<LangItem> LANGUAGES = Arrays.asList(
        // Global & South Asian
        new LangItem("en", "English", false),
        new LangItem("hi", "Hindi (हिन्दी)", false),
        new LangItem("ur", "Urdu (اردو)", true),
        new LangItem("bn", "Bengali (বাংলা)", false),
        new LangItem("mr", "Marathi (मराठी)", false),
        new LangItem("ta", "Tamil (தமிழ்)", false),
        new LangItem("te", "Telugu (తెలుగు)", false),
        new LangItem("gu", "Gujarati (ગુજરાતી)", false),
        new LangItem("pa", "Punjabi (ਪੰਜਾਬੀ)", false),
        new LangItem("ml", "Malayalam (മലയാളം)", false),
        new LangItem("kn", "Kannada (ಕನ್ನಡ)", false),
        new LangItem("ne", "Nepali (नेपाली)", false),
        // Europe & Americas
        new LangItem("es", "Spanish (Español)", false),
        new LangItem("fr", "French (Français)", false),
        new LangItem("de", "German (Deutsch)", false),
        new LangItem("pt", "Portuguese (Português)", false),
        new LangItem("it", "Italian (Italiano)", false),
        new LangItem("nl", "Dutch (Nederlands)", false),
        new LangItem("pl", "Polish (Polski)", false),
        new LangItem("ru", "Russian (Русский)", false),
        new LangItem("uk", "Ukrainian (Українська)", false),
        new LangItem("tr", "Turkish (Türkçe)", false),
        new LangItem("el", "Greek (Ελληνικά)", false),
        new LangItem("sv", "Swedish (Svenska)", false),
        // Middle East
        new LangItem("ar", "Arabic (العربية)", true),
        new LangItem("fa", "Persian (فارسی)", true),
        new LangItem("he", "Hebrew (עברית)", true),
        // East & Southeast Asia
        new LangItem("zh-CN", "Chinese (简体中文)", false),
        new LangItem("zh-TW", "Chinese (繁體中文)", false),
        new LangItem("ja", "Japanese (日本語)", false),
        new LangItem("ko", "Korean (한국어)", false),
        new LangItem("id", "Indonesian (Indonesia)", false),
        new LangItem("ms", "Malay (Melayu)", false),
        new LangItem("th", "Thai (ไทย)", false),
        new LangItem("vi", "Vietnamese (Tiếng Việt)", false),
        new LangItem("tl", "Filipino (Tagalog)", false)
    );

    static {
        SOURCE_LANGUAGES.add(new LangItem("auto", "Auto-Detect", false));
        SOURCE_LANGUAGES.addAll(LANGUAGES);
    }

    public static final List<String> QUICK_PHRASES = Arrays.asList(
        "Hello, how are you?",
        "Thank you so much",
        "I am on my way",
        "Good morning",
        "Good night",
        "I love this keyboard",
        "See you tomorrow",
        "Happy birthday"
    );

    private static final List<Map<String, String>> PHRASES = new ArrayList<>();
    private static final Map<String, Map<String, String>> WORDS = new HashMap<>();

    private static Map<String, String> row(String... kv) {
        Map<String, String> m = new HashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) m.put(kv[i], kv[i + 1]);
        return m;
    }

    static {
        PHRASES.add(row(
            "en","hello, how are you?","hi","नमस्ते, आप कैसे हैं?","ur","سلام، آپ کیسے ہیں؟","bn","হ্যালো, আপনি কেমন আছেন?",
            "mr","नमस्कार, तुम्ही कसे आहात?","ta","வணக்கம், நீங்கள் எப்படி இருக்கிறீர்கள்?","te","నమస్కారం, మీరు ఎలా ఉన్నారు?",
            "gu","નમસ્તે, તમે કેમ છો?","pa","ਸਤ ਸ੍ਰੀ ਅਕਾਲ, ਤੁਸੀਂ ਕਿਵੇਂ ਹੋ?","es","hola, ¿cómo estás?",
            "fr","bonjour, comment vas-tu ?","de","hallo, wie geht es dir?","pt","olá, como você está?",
            "it","ciao, come stai?","tr","merhaba, nasılsın?","id","halo, apa kabar?","ru","привет, как дела?",
            "ar","مرحباً، كيف حالك؟","fa","سلام، حالت چطور است؟","ja","こんにちは、お元気ですか？",
            "ko","안녕하세요, 잘 지내세요?","zh-CN","你好，你好吗？","zh-TW","你好，你好嗎？","vi","xin chào, bạn khỏe không?"));
        PHRASES.add(row(
            "en","thank you so much","hi","आपका बहुत-बहुत धन्यवाद","ur","آپ کا بہت شکریہ","bn","অনেক ধন্যবাদ",
            "mr","खूप खूप धन्यवाद","ta","மிக்க நன்றி","te","చాలా ధన్యవాదాలు","gu","ખૂબ ખૂબ આભાર","pa","ਬਹੁਤ ਧੰਨਵਾਦ",
            "es","muchas gracias","fr","merci beaucoup","de","vielen dank","pt","muito obrigado","it","grazie mille",
            "tr","çok teşekkür ederim","id","terima kasih banyak","ru","большое спасибо","ar","شكراً جزيلاً",
            "fa","خیلی ممنون","ja","本当にありがとう","ko","정말 감사합니다","zh-CN","非常感谢","zh-TW","非常感謝","vi","cảm ơn rất nhiều"));
        PHRASES.add(row(
            "en","i am on my way","hi","मैं रास्ते में हूँ","ur","میں راستے میں ہوں","bn","আমি আসছি",
            "mr","मी येत आहे","ta","நான் வந்து கொண்டிருக்கிறேன்","te","నేను వస్తున్నాను","gu","હું રસ્તામાં છું","pa","ਮੈਂ ਰਾਹ ਵਿੱਚ ਹਾਂ",
            "es","estoy en camino","fr","je suis en route","de","ich bin unterwegs","pt","estou a caminho","it","sono per strada",
            "tr","yoldayım","id","saya sedang di jalan","ru","я уже в пути","ar","أنا في طريقي","fa","در راهم",
            "ja","今向かっています","ko","지금 가고 있어요","zh-CN","我在路上了","zh-TW","我在路上了","vi","tôi đang trên đường"));
        PHRASES.add(row(
            "en","good morning","hi","सुप्रभात","ur","صبح بخیر","bn","সুপ্রভাত","mr","सुप्रभात","ta","காலை வணக்கம்",
            "te","శుభోదయం","gu","સુપ્રભાત","pa","ਸ਼ੁਭ ਸਵੇਰ","es","buenos días","fr","bonjour","de","guten morgen",
            "pt","bom dia","it","buongiorno","tr","günaydın","id","selamat pagi","ru","доброе утро","ar","صباح الخير",
            "fa","صبح بخیر","ja","おはようございます","ko","좋은 아침이에요","zh-CN","早上好","zh-TW","早安","vi","chào buổi sáng"));
        PHRASES.add(row(
            "en","good night","hi","शुभ रात्रि","ur","شب بخیر","bn","শুভ রাত্রি","mr","शुभ रात्री","ta","இனிய இரவு",
            "te","శుభ రాత్రి","gu","શુભ રાત્રી","pa","ਸ਼ੁਭ ਰਾਤ","es","buenas noches","fr","bonne nuit","de","gute nacht",
            "pt","boa noite","it","buonanotte","tr","iyi geceler","id","selamat malam","ru","спокойной ночи","ar","تصبح على خير",
            "fa","شب بخیر","ja","おやすみなさい","ko","안녕히 주무세요","zh-CN","晚安","zh-TW","晚安","vi","chúc ngủ ngon"));
        PHRASES.add(row(
            "en","see you tomorrow","hi","कल मिलते हैं","ur","کل ملتے ہیں","bn","কাল দেখা হবে","mr","उद्या भेटू","ta","நாளை சந்திப்போம்",
            "te","రేపు కలుద్దాం","gu","કાલે મળીએ","pa","ਕੱਲ੍ਹ ਮਿਲਦੇ ਹਾਂ","es","hasta mañana","fr","à demain","de","bis morgen",
            "pt","até amanhã","it","a domani","tr","yarın görüşürüz","id","sampai jumpa besok","ru","увидимся завтра","ar","أراك غداً",
            "fa","فردا می‌بینمت","ja","また明日","ko","내일 봐요","zh-CN","明天见","zh-TW","明天見","vi","hẹn gặp lại ngày mai"));
        PHRASES.add(row(
            "en","i love you","hi","मैं तुमसे प्यार करता हूँ","ur","مجھے تم سے محبت ہے","bn","আমি তোমায় ভালোবাসি",
            "mr","माझं तुझ्यावर प्रेम आहे","ta","நான் உன்னை காதலிக்கிறேன்","te","నేను నిన్ను ప్రేమిస్తున్నాను",
            "es","te quiero","fr","je t'aime","de","ich liebe dich","pt","eu te amo","it","ti amo","tr","seni seviyorum",
            "id","aku cinta kamu","ru","я тебя люблю","ar","أحبك","fa","دوستت دارم","ja","愛しています","ko","사랑해요","zh-CN","我爱你","zh-TW","我愛你"));
        PHRASES.add(row(
            "en","i love this keyboard","hi","मुझे यह कीबोर्ड बहुत पसंद है","ur","مجھے یہ کی بورڈ بہت پسند ہے","bn","আমার এই কীবোর্ডটি খুব পছন্দ",
            "mr","मला हा कीबोर्ड खूप आवडला","ta","எனக்கு இந்த விசைப்பலகை மிகவும் பிடிக்கும்","es","me encanta este teclado",
            "fr","j'adore ce clavier","de","ich liebe diese tastatur","pt","eu amo esse teclado","it","adoro questa tastiera",
            "tr","bu klavyeyi çok seviyorum","id","saya suka keyboard ini","ru","мне нравится эта клавиатура",
            "ar","أحب لوحة المفاتيح هذه","ja","このキーボードが大好き","ko","이 키보드 너무 좋아요","zh-CN","我喜欢这个键盘"));
        PHRASES.add(row(
            "en","happy birthday","hi","जन्मदिन की शुभकामनाएँ","ur","سالگرہ مبارک","bn","শুভ জন্মদিন","mr","वाढदिवसाच्या शुभेच्छा",
            "ta","பிறந்தநாள் வாழ்த்துக்கள்","te","పుట్టినరోజు శుభాకాంక్షలు","es","feliz cumpleaños","fr","joyeux anniversaire",
            "de","alles gute zum geburtstag","pt","feliz aniversário","it","buon compleanno","tr","doğum günün kutlu olsun",
            "id","selamat ulang tahun","ru","с днём рождения","ar","عيد ميلاد سعيد","ja","お誕生日おめでとう","ko","생일 축하해요","zh-CN","生日快乐"));

        WORDS.put("hello", row("hi","नमस्ते","ur","سلام","bn","নমস্কার","mr","नमस्कार","ta","வணக்கம்","te","నమస్కారం","gu","નમસ્તે","pa","ਸਤ ਸ੍ਰੀ ਅਕਾਲ","es","hola","fr","bonjour","de","hallo","pt","olá","it","ciao","tr","merhaba","id","halo","ru","привет","ar","مرحباً","fa","سلام","ja","こんにちは","ko","안녕하세요","zh-CN","你好"));
        WORDS.put("yes", row("hi","हाँ","ur","جی ہاں","bn","হ্যাঁ","mr","हो","ta","ஆம்","te","అవును","gu","હા","pa","ਹਾਂ","es","sí","fr","oui","de","ja","pt","sim","it","sì","tr","evet","id","ya","ru","да","ar","نعم","fa","بله","ja","はい","ko","네","zh-CN","是"));
        WORDS.put("no", row("hi","नहीं","ur","نہیں","bn","না","mr","नाही","ta","இல்லை","te","కాదు","gu","ના","pa","ਨਹੀਂ","es","no","fr","non","de","nein","pt","não","it","no","tr","hayır","id","tidak","ru","нет","ar","لا","fa","نه","ja","いいえ","ko","아니요","zh-CN","不"));
        WORDS.put("thanks", row("hi","धन्यवाद","ur","شکریہ","bn","ধন্যবাদ","mr","धन्यवाद","ta","நன்றி","te","ధన్యవాదాలు","gu","આભાર","pa","ਧੰਨਵਾਦ","es","gracias","fr","merci","de","danke","pt","obrigado","it","grazie","tr","teşekkürler","id","terima kasih","ru","спасибо","ar","شكراً","fa","ممنون","ja","ありがとう","ko","고마워요","zh-CN","谢谢"));
        WORDS.put("love", row("hi","प्यार","ur","محبت","bn","ভালোবাসা","mr","प्रेम","ta","அன்பு","te","ప్రేమ","es","amor","fr","amour","de","liebe","pt","amor","it","amore","tr","aşk","id","cinta","ru","любовь","ar","حب","fa","عشق","ja","愛","ko","사랑","zh-CN","爱"));
        WORDS.put("friend", row("hi","दोस्त","ur","دوست","bn","বন্ধু","mr","मित्र","ta","நண்பன்","te","మిత్రుడు","es","amigo","fr","ami","de","freund","pt","amigo","it","amico","tr","arkadaş","id","teman","ru","друг","ar","صديق","fa","دوست","ja","友達","ko","친구","zh-CN","朋友"));
        WORDS.put("good", row("hi","अच्छा","ur","اچھا","bn","ভালো","mr","छान","ta","நல்ல","te","మంచి","es","bueno","fr","bon","de","gut","pt","bom","it","buono","tr","iyi","id","baik","ru","хорошо","ar","جيد","fa","خوب","ja","良い","ko","좋은","zh-CN","好"));
        WORDS.put("happy", row("hi","खुश","ur","خوش","bn","খুশি","mr","आनंदी","ta","மகிழ்ச்சி","te","సంతోషం","es","feliz","fr","heureux","de","glücklich","pt","feliz","it","felice","tr","mutlu","id","senang","ru","счастлив","ar","سعيد","fa","خوشحال","ja","嬉しい","ko","행복해","zh-CN","开心"));
        WORDS.put("keyboard", row("hi","कीबोर्ड","ur","کی بورڈ","bn","কীবোর্ড","es","teclado","fr","clavier","de","tastatur","pt","teclado","it","tastiera","tr","klavye","id","papan ketik","ru","клавиатура","ar","لوحة المفاتيح","ja","キーボード","ko","키보드","zh-CN","键盘"));
        WORDS.put("please", row("hi","कृपया","ur","براہ کرم","bn","দয়া করে","mr","कृपया","ta","தயவுசெய்து","es","por favor","fr","s'il vous plaît","de","bitte","pt","por favor","it","per favore","tr","lütfen","id","tolong","ru","пожалуйста","ar","من فضلك","fa","لطفاً","ja","お願いします","ko","부탁해요","zh-CN","请"));
        WORDS.put("sorry", row("hi","माफ़ी","ur","معذرت","bn","দুঃখিত","mr","माफ करा","ta","மன்னிக்கவும்","es","perdón","fr","désolé","de","entschuldigung","pt","desculpe","it","scusa","tr","özür dilerim","id","maaf","ru","прости","ar","آسف","fa","ببخشید","ja","ごめん","ko","미안해","zh-CN","抱歉"));
        WORDS.put("home", row("hi","घर","ur","گھر","bn","বাড়ি","mr","घर","ta","வீடு","te","ఇల్లు","es","casa","fr","maison","de","zuhause","pt","casa","it","casa","tr","ev","id","rumah","ru","дом","ar","بيت","fa","خانه","ja","家","ko","집","zh-CN","家"));
        WORDS.put("water", row("hi","पानी","ur","پانی","bn","জল","mr","पाणी","ta","தண்ணீர்","te","నీళ్ళు","es","agua","fr","eau","de","wasser","pt","água","it","acqua","tr","su","id","air","ru","вода","ar","ماء","fa","آب","ja","水","ko","물","zh-CN","水"));
        WORDS.put("today", row("hi","आज","ur","آج","bn","আজ","mr","आज","ta","இன்று","te","ఈరోజు","es","hoy","fr","aujourd'hui","de","heute","pt","hoje","it","oggi","tr","bugün","id","hari ini","ru","сегодня","ar","اليوم","fa","امروز","ja","今日","ko","오늘","zh-CN","今天"));
        WORDS.put("tomorrow", row("hi","कल","ur","کل","bn","আগামীকাল","mr","उद्या","ta","நாளை","te","రేపు","es","mañana","fr","demain","de","morgen","pt","amanhã","it","domani","tr","yarın","id","besok","ru","завтра","ar","غداً","fa","فردا","ja","明日","ko","내일","zh-CN","明天"));
    }

    public static String translateOffline(String raw, String from, String to) {
        String text = raw == null ? "" : raw.trim();
        if (text.isEmpty() || from.equals(to)) return text;
        String srcCode = "auto".equals(from) ? "en" : from;
        String norm = text.toLowerCase().replaceAll("[¿¡!?.,।۔]", "").replaceAll("\\s+", " ").trim();

        for (Map<String, String> p : PHRASES) {
            // If auto, search all languages in phrase entry!
            if ("auto".equals(from)) {
                for (String v : p.values()) {
                    if (v != null && v.toLowerCase().replaceAll("[¿¡!?.,।۔]", "").replaceAll("\\s+", " ").trim().equals(norm)) {
                        if (p.get(to) != null) return p.get(to);
                    }
                }
            } else {
                String src = p.get(srcCode);
                if (src != null) {
                    String sn = src.toLowerCase().replaceAll("[¿¡!?.,।۔]", "").replaceAll("\\s+", " ").trim();
                    if (sn.equals(norm) && p.get(to) != null) return p.get(to);
                }
            }
        }

        Matcher m = Pattern.compile("(\\s+|[.,!?।۔]+|[^\\s.,!?।۔]+)").matcher(text);
        StringBuilder sb = new StringBuilder();
        boolean replaced = false;
        while (m.find()) {
            String tok = m.group();
            String low = tok.toLowerCase();
            if ("en".equals(srcCode)) {
                Map<String, String> wm = WORDS.get(low);
                if (wm != null && wm.get(to) != null) { sb.append(wm.get(to)); replaced = true; }
                else sb.append(tok);
            } else {
                String found = null;
                for (Map.Entry<String, Map<String, String>> e : WORDS.entrySet()) {
                    String s = e.getValue().get(srcCode);
                    if (s != null && s.toLowerCase().equals(low)) {
                        found = "en".equals(to) ? e.getKey() : e.getValue().get(to);
                        break;
                    }
                }
                if (found != null) { sb.append(found); replaced = true; }
                else sb.append(tok);
            }
        }
        return replaced ? sb.toString() : "[" + to.toUpperCase() + "] " + text;
    }

    public static void translateAsync(final String raw, final String from, final String to, boolean online, final Callback cb) {
        final String text = raw == null ? "" : raw.trim();
        if (text.isEmpty() || from.equals(to)) {
            cb.onResult(text, false);
            return;
        }
        if (!online) {
            cb.onResult(translateOffline(text, from, to), false);
            return;
        }
        new Thread(() -> {
            HttpURLConnection conn = null;
            try {
                String q = URLEncoder.encode(text, "UTF-8");
                String url = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=" + from + "&tl=" + to + "&dt=t&q=" + q;
                conn = (HttpURLConnection) new URL(url).openConnection();
                conn.setConnectTimeout(4500);
                conn.setReadTimeout(5000);
                conn.setRequestMethod("GET");
                conn.setRequestProperty("User-Agent", "TypewriterKeyboard/1.2");
                if (conn.getResponseCode() == 200) {
                    StringBuilder body = new StringBuilder();
                    try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"))) {
                        String line;
                        while ((line = br.readLine()) != null) body.append(line);
                    }
                    JSONArray chunks = new JSONArray(body.toString()).getJSONArray(0);
                    StringBuilder out = new StringBuilder();
                    for (int i = 0; i < chunks.length(); i++) {
                        out.append(chunks.getJSONArray(i).optString(0, ""));
                    }
                    String res = out.toString().trim();
                    if (!res.isEmpty()) {
                        cb.onResult(res, true);
                        return;
                    }
                }
            } catch (Exception ignored) {
            } finally {
                if (conn != null) conn.disconnect();
            }
            cb.onResult(translateOffline(text, from, to), false);
        }).start();
    }

    public static boolean isRtl(String code) {
        for (LangItem l : LANGUAGES) if (l.code.equals(code)) return l.isRtl;
        return false;
    }

    public static String labelFor(String code) {
        for (LangItem l : SOURCE_LANGUAGES) if (l.code.equals(code)) return l.label;
        return code.toUpperCase();
    }
}
