package com.typewriter.keyboard;

import java.util.*;

/**
 * Curated everyday vocabulary & accent/typo auto-corrections for non-English keyboard layouts.
 */
public class MultiLangPredictions {
    public static final Map<String, String[]> DICTS = new HashMap<>();
    public static final Map<String, Map<String, String>> FIXES = new HashMap<>();
    public static final Map<String, List<String>> DEFAULTS = new HashMap<>();

    private static Map<String, String> map(String... kv) {
        Map<String, String> m = new HashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) m.put(kv[i], kv[i + 1]);
        return m;
    }

    static {
        // Spanish
        DICTS.put("es", new String[]{"hola","buenos","días","buenas","noches","tardes","gracias","muchas","por","favor","cómo","estás","estoy","bien","mal","amigo","amiga","familia","amor","casa","trabajo","mañana","hoy","ayer","ahora","siempre","nunca","todo","nada","algo","muy","pero","porque","también","después","antes","tiempo","vida","feliz","qué","quién","dónde","cuándo","sí","no","claro","perdón","teclado","mensaje","llamar","luego","quiero","puedo","tengo","voy","está","están","aquí","allí","sobre","hasta","pronto","cumpleaños","música","comida","agua","café","noche","día","semana","año","hermano","hermana","madre","padre","gente","mundo","bueno","buena","mejor","genial","hermoso","bonito"});
        FIXES.put("es", map("manana","mañana","como","cómo","tambien","también","esta","está","despues","después","si","sí","dias","días","gracias","gracias","musica","música","ano","año","nino","niño","espanol","español","aqui","aquí","alli","allí","quien","quién","donde","dónde","cuando","cuándo","perdon","perdón"));
        DEFAULTS.put("es", Arrays.asList("Hola", "Gracias", "Cómo"));

        // French
        DICTS.put("fr", new String[]{"bonjour","bonsoir","salut","merci","beaucoup","s'il","vous","plaît","comment","allez","vas","tu","je","suis","bien","très","mal","oui","non","avec","pour","dans","mais","donc","tout","rien","ami","amie","famille","amour","maison","travail","demain","aujourd'hui","hier","maintenant","toujours","jamais","encore","aussi","après","avant","temps","vie","heureux","heureuse","être","avoir","faire","aller","dire","pouvoir","vouloir","voilà","pardon","désolé","clavier","message","appel","bientôt","nuit","matin","jour","soir","anniversaire","musique","eau","café","pain","beau","belle","super","génial","parfait","monde"});
        FIXES.put("fr", map("ca","ça","etre","être","tres","très","voila","voilà","desole","désolé","bientot","bientôt","apres","après","francais","français","plait","plaît","ecole","école","ete","été","deja","déjà","aussi","aussi"));
        DEFAULTS.put("fr", Arrays.asList("Bonjour", "Merci", "Je"));

        // German
        DICTS.put("de", new String[]{"hallo","guten","morgen","tag","abend","nacht","danke","vielen","dank","bitte","wie","geht","es","dir","ihnen","mir","gut","sehr","schlecht","ja","nein","vielleicht","freund","freundin","familie","liebe","haus","arbeit","heute","jetzt","immer","nie","schon","noch","auch","aber","weil","oder","und","mit","für","über","unter","schön","toll","super","perfekt","glücklich","zeit","leben","wasser","kaffee","essen","musik","geburtstag","tschüss","bis","bald","tastatur","nachricht","anrufen","später","ich","bin","habe","kann","will","wir","sie","das","ist","sind","nicht","kein","keine","alles","nichts","entschuldigung"});
        FIXES.put("de", map("fur","für","uber","über","schon","schön","glucklich","glücklich","tschuss","tschüss","spater","später","danke","danke","morgen","Morgen","grusse","grüße","gross","groß","strasse","straße","mochte","möchte","konnen","können"));
        DEFAULTS.put("de", Arrays.asList("Hallo", "Danke", "Ich"));

        // Portuguese
        DICTS.put("pt", new String[]{"olá","oi","bom","dia","boa","tarde","noite","obrigado","obrigada","muito","por","favor","como","você","está","estou","bem","mal","sim","não","talvez","amigo","amiga","família","amor","casa","trabalho","hoje","amanhã","ontem","agora","sempre","nunca","tudo","nada","algo","também","depois","antes","tempo","vida","feliz","desculpe","parabéns","teclado","mensagem","ligar","depois","água","café","comida","música","lindo","linda","ótimo","legal","perfeito","mundo","gente","quero","posso","tenho","estamos","aqui","onde","quando","porque"});
        FIXES.put("pt", map("nao","não","voce","você","tambem","também","amanha","amanhã","ola","olá","otimo","ótimo","agua","água","musica","música","familia","família","parabens","parabéns","coracao","coração","so","só","ja","já","ate","até"));
        DEFAULTS.put("pt", Arrays.asList("Olá", "Obrigado", "Tudo"));

        // Italian
        DICTS.put("it", new String[]{"ciao","buongiorno","buonasera","buonanotte","grazie","mille","prego","per","favore","come","stai","sto","bene","male","molto","sì","no","forse","amico","amica","famiglia","amore","casa","lavoro","oggi","domani","ieri","adesso","sempre","mai","tutto","niente","anche","dopo","prima","tempo","vita","felice","scusa","mi","dispiace","tastiera","messaggio","chiamare","tardi","acqua","caffè","cibo","pizza","musica","bello","bella","ottimo","perfetto","sono","hai","voglio","posso","qui","dove","quando","perché","che","buono","auguri","compleanno"});
        FIXES.put("it", map("perche","perché","caffe","caffè","si","sì","piu","più","gia","già","citta","città","cosi","così","puo","può","lunedi","lunedì","martedi","martedì"));
        DEFAULTS.put("it", Arrays.asList("Ciao", "Grazie", "Come"));

        // Turkish
        DICTS.put("tr", new String[]{"merhaba","selam","günaydın","iyi","geceler","akşamlar","teşekkür","ederim","teşekkürler","sağol","lütfen","nasılsın","iyiyim","evet","hayır","belki","arkadaş","aile","aşk","sevgi","ev","iş","bugün","yarın","dün","şimdi","her","zaman","asla","çok","güzel","harika","süper","mutlu","mutluluk","özür","dilerim","klavye","mesaj","ara","sonra","su","kahve","yemek","müzik","doğum","günü","kutlu","olsun","ben","sen","biz","siz","onlar","var","yok","tamam","görüşürüz","canım","hayat"});
        FIXES.put("tr", map("gunaydin","günaydın","tesekkur","teşekkür","tesekkurler","teşekkürler","lutfen","lütfen","nasilsin","nasılsın","guzel","güzel","cok","çok","hayir","hayır","gorusuruz","görüşürüz","yarin","yarın","simdi","şimdi","ozur","özür","muzik","müzik","aksam","akşam","dogum","doğum","iyiyim","iyiyim"));
        DEFAULTS.put("tr", Arrays.asList("Merhaba", "Teşekkürler", "İyi"));

        // Indonesian
        DICTS.put("id", new String[]{"halo","hai","selamat","pagi","siang","sore","malam","terima","kasih","banyak","sama","apa","kabar","baik","sehat","ya","tidak","mungkin","tolong","maaf","teman","keluarga","cinta","rumah","kerja","hari","ini","besok","kemarin","sekarang","selalu","tidak","pernah","semua","bagus","keren","senang","bahagia","ulang","tahun","air","kopi","makan","musik","pesan","telepon","nanti","sampai","jumpa","saya","aku","kamu","kita","mereka","bisa","mau","sudah","belum","dengan","untuk","dari","di","ke"});
        DEFAULTS.put("id", Arrays.asList("Halo", "Terima", "Selamat"));

        // Russian
        DICTS.put("ru", new String[]{"привет","здравствуйте","доброе","утро","добрый","день","вечер","спокойной","ночи","спасибо","большое","пожалуйста","извини","прости","как","дела","хорошо","отлично","нормально","плохо","да","нет","может","быть","друг","подруга","семья","люблю","любовь","дом","работа","сегодня","завтра","вчера","сейчас","всегда","никогда","всё","ничего","очень","круто","супер","красивый","счастлив","время","жизнь","вода","кофе","еда","музыка","день","рождения","поздравляю","клавиатура","сообщение","позвони","позже","увидимся","скоро","я","ты","мы","вы","они","это","что","где","когда","почему","буду","хочу","могу"});
        FIXES.put("ru", map("все","всё","еще","ещё","сейчас","сейчас"));
        DEFAULTS.put("ru", Arrays.asList("Привет", "Спасибо", "Как"));

        // Hindi (Devanagari)
        DICTS.put("hi", new String[]{"नमस्ते","नमस्कार","धन्यवाद","शुक्रिया","कृपया","माफ़","कीजिए","आप","कैसे","हैं","मैं","ठीक","हूँ","है","अच्छा","बहुत","बढ़िया","सुप्रभात","शुभ","रात्रि","दोस्त","परिवार","प्यार","घर","काम","आज","कल","अभी","हमेशा","कभी","नहीं","हाँ","शायद","क्या","कहाँ","कब","क्यों","कौन","रास्ते","में","मिलते","जल्दी","खाना","पानी","चाय","कॉफ़ी","संगीत","जन्मदिन","बधाई","कीबोर्ड","टाइपराइटर","संदेश","कॉल","करना","बाद","तुम","हम","वो","यह","वह","कर","रहा","रही","हो","गया","गई","मेरा","तेरा","आपका","सब","कुछ","थोड़ा","सुंदर","खुश"});
        DEFAULTS.put("hi", Arrays.asList("नमस्ते", "मैं", "आप"));

        // Marathi
        DICTS.put("mr", new String[]{"नमस्कार","धन्यवाद","कृपया","माफ","करा","तुम्ही","कसे","आहात","मी","छान","आहे","खूप","सुप्रभात","शुभ","रात्री","मित्र","कुटुंब","प्रेम","घर","काम","आज","उद्या","काल","आत्ता","नेहमी","कधी","नाही","हो","काय","कुठे","कधी","का","कोण","जेवण","पाणी","चहा","कॉफी","संगीत","वाढदिवस","शुभेच्छा","कीबोर्ड","संदेश","कॉल","भेटू","नंतर","आम्ही","तू","ते","हे","माझं","तुझं","तुमचं","सर्व","काही","आनंदी"});
        DEFAULTS.put("mr", Arrays.asList("नमस्कार", "मी", "छान"));

        // Bengali
        DICTS.put("bn", new String[]{"নমস্কার","হ্যালো","ধন্যবাদ","দয়া","করে","দুঃখিত","আপনি","কেমন","আছেন","তুমি","আছো","আমি","ভালো","আছি","অনেক","সুন্দর","সুপ্রভাত","শুভ","রাত্রি","জন্মদিন","বন্ধু","পরিবার","ভালোবাসা","বাড়ি","কাজ","আজ","আগামীকাল","গতকাল","এখন","সবসময়","কখনো","না","হ্যাঁ","হয়তো","কি","কোথায়","কখন","কেন","কে","খাবার","জল","চা","কফি","গান","কীবোর্ড","মেসেজ","কল","পরে","দেখা","হবে","আমরা","তোমার","আমার","সব","কিছু","খুশি"});
        DEFAULTS.put("bn", Arrays.asList("নমস্কার", "আমি", "ভালো"));

        // Tamil
        DICTS.put("ta", new String[]{"வணக்கம்","நன்றி","மிக்க","தயவுசெய்து","மன்னிக்கவும்","நீங்கள்","எப்படி","இருக்கிறீர்கள்","நான்","நன்றாக","இருக்கிறேன்","நல்ல","மிகவும்","அழகு","காலை","இரவு","பிறந்தநாள்","வாழ்த்துக்கள்","நண்பன்","குடும்பம்","அன்பு","வீடு","வேலை","இன்று","நாளை","நேற்று","இப்போது","எப்போதும்","இல்லை","ஆம்","என்ன","எங்கே","எப்போது","ஏன்","யார்","உணவு","தண்ணீர்","தேநீர்","காபி","இசை","செய்தி","அழைக்கிறேன்","பிறகு","சந்திப்போம்","நாம்","என்","உன்","மகிழ்ச்சி","விசைப்பலகை"});
        DEFAULTS.put("ta", Arrays.asList("வணக்கம்", "நன்றி", "நான்"));

        // Gujarati
        DICTS.put("gu", new String[]{"નમસ્તે","આભાર","ખૂબ","કૃપા","કરીને","માફ","કરો","તમે","કેમ","છો","હું","મજામાં","છું","સરસ","સુંદર","સુપ્રભાત","શુભ","રાત્રી","જન્મદિવસ","મિત્ર","પરિવાર","પ્રેમ","ઘર","કામ","આજે","કાલે","હવે","હંમેશા","ના","હા","શું","ક્યાં","ક્યારે","કેમ","કોણ","જમવાનું","પાણી","ચા","કોફી","સંગીત","મળીએ","પછી","આપણે","મારું","તમારું","બધું","ખુશ"});
        DEFAULTS.put("gu", Arrays.asList("નમસ્તે", "હું", "તમે"));

        // Punjabi
        DICTS.put("pa", new String[]{"ਸਤ","ਸ੍ਰੀ","ਅਕਾਲ","ਧੰਨਵਾਦ","ਬਹੁਤ","ਕਿਰਪਾ","ਕਰਕੇ","ਮਾਫ਼","ਕਰੋ","ਤੁਸੀਂ","ਕਿਵੇਂ","ਹੋ","ਮੈਂ","ਠੀਕ","ਹਾਂ","ਵਧੀਆ","ਸੋਹਣਾ","ਸ਼ੁਭ","ਸਵੇਰ","ਰਾਤ","ਜਨਮਦਿਨ","ਦੋਸਤ","ਪਰਿਵਾਰ","ਪਿਆਰ","ਘਰ","ਕੰਮ","ਅੱਜ","ਕੱਲ੍ਹ","ਹੁਣ","ਹਮੇਸ਼ਾ","ਨਹੀਂ","ਹਾਂ","ਕੀ","ਕਿੱਥੇ","ਕਦੋਂ","ਕਿਉਂ","ਕੌਣ","ਖਾਣਾ","ਪਾਣੀ","ਚਾਹ","ਕਾਫੀ","ਸੰਗੀਤ","ਮਿਲਦੇ","ਬਾਅਦ","ਅਸੀਂ","ਮੇਰਾ","ਤੁਹਾਡਾ","ਸਭ","ਖੁਸ਼"});
        DEFAULTS.put("pa", Arrays.asList("ਸਤ ਸ੍ਰੀ ਅਕਾਲ", "ਧੰਨਵਾਦ", "ਮੈਂ"));

        // Telugu
        DICTS.put("te", new String[]{"నమస్కారం","ధన్యవాదాలు","చాలా","దయచేసి","క్షమించండి","మీరు","ఎలా","ఉన్నారు","నేను","బాగున్నాను","మంచి","అందమైన","శుభోదయం","శుభ","రాత్రి","పుట్టినరోజు","శుభాకాంక్షలు","మిత్రుడు","కుటుంబం","ప్రేమ","ఇల్లు","పని","ఈరోజు","రేపు","నిన్న","ఇప్పుడు","ఎల్లప్పుడూ","కాదు","అవును","ఏమిటి","ఎక్కడ","ఎప్పుడు","ఎందుకు","ఎవరు","భోజనం","నీళ్ళు","టీ","కాఫీ","సంగీతం","కలుద్దాం","తర్వాత","మనం","నా","మీ","సంతోషం"});
        DEFAULTS.put("te", Arrays.asList("నమస్కారం", "ధన్యవాదాలు", "నేను"));

        // Urdu (RTL)
        DICTS.put("ur", new String[]{"سلام","شکریہ","بہت","براہ","کرم","معاف","کریں","آپ","کیسے","ہیں","میں","ٹھیک","ہوں","ہے","اچھا","بہترین","صبح","بخیر","شب","سالگرہ","مبارک","دوست","خاندان","محبت","گھر","کام","آج","کل","ابھی","ہمیشہ","کبھی","نہیں","جی","ہاں","شاید","کیا","کہاں","کب","کیوں","کون","راستے","ملتے","جلدی","کھانا","پانی","چائے","کافی","موسیقی","کی بورڈ","پیغام","کال","بعد","ہم","تم","میرا","آپ کا","سب","کچھ","خوبصورت","خوش"});
        DEFAULTS.put("ur", Arrays.asList("سلام", "شکریہ", "آپ"));

        // Arabic (RTL)
        DICTS.put("ar", new String[]{"مرحباً","السلام","عليكم","شكراً","جزيلاً","من","فضلك","آسف","كيف","حالك","أنا","بخير","الحمد","لله","جيد","رائع","جميل","صباح","الخير","مساء","تصبح","على","عيد","ميلاد","سعيد","صديق","عائلة","حب","حبيبي","بيت","عمل","اليوم","غداً","أمس","الآن","دائماً","أبداً","لا","نعم","ربما","ماذا","أين","متى","لماذا","طعام","ماء","قهوة","شاي","موسيقى","لوحة","رسالة","اتصل","لاحقاً","أراك","قريباً","نحن","أنت","كل","شيء","ممتاز"});
        DEFAULTS.put("ar", Arrays.asList("مرحباً", "شكراً", "كيف"));
    }
}
