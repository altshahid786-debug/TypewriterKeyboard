package com.typewriter.keyboard;

import org.json.JSONArray;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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

    public static final List<LangItem> LANGUAGES = Arrays.asList(
        new LangItem("en", "English", false),
        new LangItem("hi", "Hindi (हिन्दी)", false),
        new LangItem("ur", "Urdu (اردو)", true),
        new LangItem("es", "Spanish", false),
        new LangItem("fr", "French", false),
        new LangItem("de", "German", false),
        new LangItem("ar", "Arabic (العربية)", true),
        new LangItem("ja", "Japanese (日本語)", false),
        new LangItem("ko", "Korean (한국어)", false),
        new LangItem("pt", "Portuguese", false),
        new LangItem("it", "Italian", false),
        new LangItem("ru", "Russian", false),
        new LangItem("zh", "Chinese (中文)", false)
    );

    public static final List<String> QUICK_PHRASES = Arrays.asList(
        "Hello, how are you?",
        "Thank you so much",
        "I am on my way",
        "Good morning",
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
        PHRASES.add(row("en","hello, how are you?","hi","नमस्ते, आप कैसे हैं?","ur","سلام، آپ کیسے ہیں؟","es","hola, ¿cómo estás?","fr","bonjour, comment vas-tu ?","de","hallo, wie geht es dir?","ar","مرحباً، كيف حالك؟","ja","こんにちは、お元気ですか？","ko","안녕하세요, 잘 지내세요?","pt","olá, como você está?","it","ciao, come stai?","ru","привет, как дела?","zh","你好，你好吗？"));
        PHRASES.add(row("en","thank you so much","hi","आपका बहुत-बहुत धन्यवाद","ur","آپ کا بہت شکریہ","es","muchas gracias","fr","merci beaucoup","de","vielen dank","ar","شكراً جزيلاً","ja","本当にありがとう","ko","정말 감사합니다","pt","muito obrigado","it","grazie mille","ru","большое спасибо","zh","非常感谢"));
        PHRASES.add(row("en","i am on my way","hi","मैं रास्ते में हूँ","ur","میں راستے میں ہوں","es","estoy en camino","fr","je suis en route","de","ich bin unterwegs","ar","أنا في طريقي","ja","今向かっています","ko","지금 가고 있어요","pt","estou a caminho","it","sono per strada","ru","я уже в пути","zh","我在路上了"));
        PHRASES.add(row("en","good morning","hi","सुप्रभात","ur","صبح بخیر","es","buenos días","fr","bonjour","de","guten morgen","ar","صباح الخير","ja","おはようございます","ko","좋은 아침이에요","pt","bom dia","it","buongiorno","ru","доброе утро","zh","早上好"));
        PHRASES.add(row("en","good night","hi","शुभ रात्रि","ur","شب بخیر","es","buenas noches","fr","bonne nuit","de","gute nacht","ar","تصبح على خير","ja","おやすみなさい","ko","안녕히 주무세요","pt","boa noite","it","buonanotte","ru","спокойной ночи","zh","晚安"));
        PHRASES.add(row("en","see you tomorrow","hi","कल मिलते हैं","ur","کل ملتے ہیں","es","hasta mañana","fr","à demain","de","bis morgen","ar","أراك غداً","ja","また明日","ko","내일 봐요","pt","até amanhã","it","a domani","ru","увидимся завтра","zh","明天见"));
        PHRASES.add(row("en","i love you","hi","मैं तुमसे प्यार करता हूँ","ur","مجھے تم سے محبت ہے","es","te quiero","fr","je t'aime","de","ich liebe dich","ar","أحبك","ja","愛しています","ko","사랑해요","pt","eu te amo","it","ti amo","ru","я тебя люблю","zh","我爱你"));
        PHRASES.add(row("en","where are you","hi","आप कहाँ हैं?","ur","آپ کہاں ہیں؟","es","¿dónde estás?","fr","où es-tu ?","de","wo bist du?","ar","أين أنت؟","ja","どこにいますか？","ko","어디에 있어요?","pt","onde você está?","it","dove sei?","ru","где ты?","zh","你在哪里？"));
        PHRASES.add(row("en","i am sorry","hi","मुझे माफ़ कीजिए","ur","مجھے معاف کر دیں","es","lo siento","fr","je suis désolé","de","es tut mir leid","ar","أنا آسف","ja","ごめんなさい","ko","죄송합니다","pt","desculpe","it","mi dispiace","ru","извини","zh","对不起"));
        PHRASES.add(row("en","i love this keyboard","hi","मुझे यह कीबोर्ड बहुत पसंद है","ur","مجھے یہ کی بورڈ بہت پسند ہے","es","me encanta este teclado","fr","j'adore ce clavier","de","ich liebe diese tastatur","ar","أحب لوحة المفاتيح هذه","ja","このキーボードが大好き","ko","이 키보드 너무 좋아요","pt","eu amo esse teclado","it","adoro questa tastiera","ru","мне нравится эта клавиатура","zh","我喜欢这个键盘"));
        PHRASES.add(row("en","happy birthday","hi","जन्मदिन की शुभकामनाएँ","ur","سالگرہ مبارک","es","feliz cumpleaños","fr","joyeux anniversaire","de","alles gute zum geburtstag","ar","عيد ميلاد سعيد","ja","お誕生日おめでとう","ko","생일 축하해요","pt","feliz aniversário","it","buon compleanno","ru","с днём рождения","zh","生日快乐"));
        PHRASES.add(row("en","call me later","hi","मुझे बाद में कॉल करना","ur","مجھے بعد میں کال کریں","es","llámame más tarde","fr","appelle-moi plus tard","de","ruf mich später an","ar","اتصل بي لاحقاً","ja","後で電話して","ko","나중에 전화해줘","pt","me liga mais tarde","it","chiamami più tardi","ru","позвони мне позже","zh","晚点给我打电话"));

        WORDS.put("hello", row("hi","नमस्ते","ur","سلام","es","hola","fr","bonjour","de","hallo","ar","مرحباً","ja","こんにちは","ko","안녕하세요","pt","olá","it","ciao","ru","привет","zh","你好"));
        WORDS.put("hi", row("hi","नमस्ते","ur","سلام","es","hola","fr","salut","de","hi","ar","أهلاً","ja","やあ","ko","안녕","pt","oi","it","ciao","ru","привет","zh","嗨"));
        WORDS.put("bye", row("hi","अलविदा","ur","خدا حافظ","es","adiós","fr","au revoir","de","tschüss","ar","وداعاً","ja","じゃあね","ko","잘 가","pt","tchau","it","ciao","ru","пока","zh","再见"));
        WORDS.put("yes", row("hi","हाँ","ur","جی ہاں","es","sí","fr","oui","de","ja","ar","نعم","ja","はい","ko","네","pt","sim","it","sì","ru","да","zh","是"));
        WORDS.put("no", row("hi","नहीं","ur","نہیں","es","no","fr","non","de","nein","ar","لا","ja","いいえ","ko","아니요","pt","não","it","no","ru","нет","zh","不"));
        WORDS.put("thanks", row("hi","धन्यवाद","ur","شکریہ","es","gracias","fr","merci","de","danke","ar","شكراً","ja","ありがとう","ko","고마워요","pt","obrigado","it","grazie","ru","спасибо","zh","谢谢"));
        WORDS.put("love", row("hi","प्यार","ur","محبت","es","amor","fr","amour","de","liebe","ar","حب","ja","愛","ko","사랑","pt","amor","it","amore","ru","любовь","zh","爱"));
        WORDS.put("friend", row("hi","दोस्त","ur","دوست","es","amigo","fr","ami","de","freund","ar","صديق","ja","友達","ko","친구","pt","amigo","it","amico","ru","друг","zh","朋友"));
        WORDS.put("good", row("hi","अच्छा","ur","اچھا","es","bueno","fr","bon","de","gut","ar","جيد","ja","良い","ko","좋은","pt","bom","it","buono","ru","хорошо","zh","好"));
        WORDS.put("happy", row("hi","खुश","ur","خوش","es","feliz","fr","heureux","de","glücklich","ar","سعيد","ja","嬉しい","ko","행복해","pt","feliz","it","felice","ru","счастлив","zh","开心"));
        WORDS.put("keyboard", row("hi","कीबोर्ड","ur","کی بورڈ","es","teclado","fr","clavier","de","tastatur","ar","لوحة المفاتيح","ja","キーボード","ko","키보드","pt","teclado","it","tastiera","ru","клавиатура","zh","键盘"));
        WORDS.put("typewriter", row("hi","टाइपराइटर","ur","ٹائپ رائٹر","es","máquina de escribir","fr","machine à écrire","de","schreibmaschine","ar","آلة كاتبة","ja","タイプライター","ko","타자기","pt","máquina de escrever","it","macchina da scrivere","ru","пишущая машинка","zh","打字机"));
        WORDS.put("beautiful", row("hi","सुंदर","ur","خوبصورت","es","hermoso","fr","beau","de","schön","ar","جميل","ja","美しい","ko","아름다워","pt","bonito","it","bello","ru","красивый","zh","美丽"));
        WORDS.put("water", row("hi","पानी","ur","پانی","es","agua","fr","eau","de","wasser","ar","ماء","ja","水","ko","물","pt","água","it","acqua","ru","вода","zh","水"));
        WORDS.put("coffee", row("hi","कॉफ़ी","ur","کافی","es","café","fr","café","de","kaffee","ar","قهوة","ja","コーヒー","ko","커피","pt","café","it","caffè","ru","кофе","zh","咖啡"));
        WORDS.put("home", row("hi","घर","ur","گھر","es","casa","fr","maison","de","zuhause","ar","بيت","ja","家","ko","집","pt","casa","it","casa","ru","дом","zh","家"));
        WORDS.put("today", row("hi","आज","ur","آج","es","hoy","fr","aujourd'hui","de","heute","ar","اليوم","ja","今日","ko","오늘","pt","hoje","it","oggi","ru","сегодня","zh","今天"));
        WORDS.put("tomorrow", row("hi","कल","ur","کل","es","mañana","fr","demain","de","morgen","ar","غداً","ja","明日","ko","내일","pt","amanhã","it","domani","ru","завтра","zh","明天"));
        WORDS.put("please", row("hi","कृपया","ur","براہ کرم","es","por favor","fr","s'il vous plaît","de","bitte","ar","من فضلك","ja","お願いします","ko","부탁해요","pt","por favor","it","per favore","ru","пожалуйста","zh","请"));
        WORDS.put("sorry", row("hi","माफ़ी","ur","معذرت","es","perdón","fr","désolé","de","entschuldigung","ar","آسف","ja","ごめん","ko","미안해","pt","desculpe","it","scusa","ru","прости","zh","抱歉"));
    }

    public static String translateOffline(String raw, String from, String to) {
        String text = raw == null ? "" : raw.trim();
        if (text.isEmpty() || from.equals(to)) return text;
        String norm = text.toLowerCase().replaceAll("[¿¡!?.,]", "").replaceAll("\\s+", " ").trim();

        for (Map<String, String> p : PHRASES) {
            String src = p.get(from);
            if (src != null) {
                String sn = src.toLowerCase().replaceAll("[¿¡!?.,]", "").replaceAll("\\s+", " ").trim();
                if (sn.equals(norm) && p.get(to) != null) return p.get(to);
            }
        }

        Matcher m = Pattern.compile("(\\s+|[.,!?]+|[^\\s.,!?]+)").matcher(text);
        StringBuilder sb = new StringBuilder();
        boolean replaced = false;
        while (m.find()) {
            String tok = m.group();
            String low = tok.toLowerCase();
            if ("en".equals(from)) {
                Map<String, String> wm = WORDS.get(low);
                if (wm != null && wm.get(to) != null) { sb.append(wm.get(to)); replaced = true; }
                else sb.append(tok);
            } else {
                String found = null;
                for (Map.Entry<String, Map<String, String>> e : WORDS.entrySet()) {
                    String s = e.getValue().get(from);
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
                conn.setConnectTimeout(4000);
                conn.setReadTimeout(4500);
                conn.setRequestMethod("GET");
                conn.setRequestProperty("User-Agent", "TypewriterKeyboard/1.0");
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
}
