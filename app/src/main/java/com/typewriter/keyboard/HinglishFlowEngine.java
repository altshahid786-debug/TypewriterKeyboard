package com.typewriter.keyboard;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Offline, zero-key Wispr Flow-style Voice Polish & Hinglish Engine.
 *
 * Runs instantaneously on Android's SpeechRecognizer hypotheses (or pure JVM tests):
 *  1. Devanagari -> natural Roman Hinglish conversion (280+ curated conversational words
 *     + rule-based phonetic transliteration with word-final schwa deletion) in "hinglish"/"en" mode.
 *  2. Spoken punctuation & newline commands (English + Hindi/Hinglish).
 *  3. Self-correction backtrack cleanup ("5 actually 6 pm" -> "6 pm", "5 baje nahi 6 baje" -> "6 baje").
 *  4. Filler-word & stutter cleanup (protects intentional Hindi reduplications like "dheere dheere").
 *  5. Time / number / INR currency normalization ("five pm" -> "5 pm", "500 rupees" -> "₹500").
 *  6. Smart auto-punctuation (English + Hinglish question detection) & capitalization.
 *  7. 4 output styles: "polish", "chat", "formal", "bullets".
 */
public class HinglishFlowEngine {

    /** Top biasing phrases passed to Android 13+ SpeechRecognizer (EXTRA_BIASING_STRINGS, <= 100). */
    public static final String[] BIAS_PHRASES = {
        "Hinglish", "haan", "nahi", "accha", "theek hai", "bhai", "yaar", "dost", "bhaiya", "didi",
        "kya", "kaise", "kahan", "kab", "kyunki", "matlab", "baje", "kal", "parso", "aaj", "abhi",
        "bahut", "thoda", "jaldi", "chalo", "ruko", "suno", "batao", "bhej", "bhejo", "milte hain",
        "baat", "kaam", "ghar", "paise", "rupees", "biryani", "chai", "nashta", "khana", "paani",
        "WhatsApp", "UPI", "GPay", "PhonePe", "Paytm", "Swiggy", "Zomato", "Flipkart", "meeting",
        "message", "office", "call", "email", "project", "update", "confirm", "cancel", "Diwali",
        "shukriya", "namaste", "ji", "arre", "sach mein", "pakka", "zaroor", "bilkul", "samajh",
        "wait", "actually", "no wait", "sorry make that", "comma", "period", "full stop",
        "question mark", "new line", "new paragraph",
        "bro", "bruh", "lowkey", "highkey", "no cap", "fr", "ngl", "tbh", "rizz", "slay",
        "vibe", "jugaad", "bindaas", "mast", "jhakaas", "bawaal", "gazab", "timepass", "macha"
    };

    private static final Map<String, String> HI_WORD_MAP = new HashMap<>();
    static {
        // Pronouns & particles
        HI_WORD_MAP.put("मैं", "main");
        HI_WORD_MAP.put("मै", "main");
        HI_WORD_MAP.put("मेरा", "mera");
        HI_WORD_MAP.put("मेरी", "meri");
        HI_WORD_MAP.put("मेरे", "mere");
        HI_WORD_MAP.put("मुझे", "mujhe");
        HI_WORD_MAP.put("मुझसे", "mujhse");
        HI_WORD_MAP.put("मुझको", "mujhko");
        HI_WORD_MAP.put("हम", "hum");
        HI_WORD_MAP.put("हमारा", "humara");
        HI_WORD_MAP.put("हमारी", "humari");
        HI_WORD_MAP.put("हमारे", "humare");
        HI_WORD_MAP.put("हमें", "humein");
        HI_WORD_MAP.put("तुम", "tum");
        HI_WORD_MAP.put("तुम्हारा", "tumhara");
        HI_WORD_MAP.put("तुम्हारी", "tumhari");
        HI_WORD_MAP.put("तुम्हारे", "tumhare");
        HI_WORD_MAP.put("तुम्हें", "tumhein");
        HI_WORD_MAP.put("तू", "tu");
        HI_WORD_MAP.put("तेरा", "tera");
        HI_WORD_MAP.put("तेरी", "teri");
        HI_WORD_MAP.put("तेरे", "tere");
        HI_WORD_MAP.put("तुझे", "tujhe");
        HI_WORD_MAP.put("आप", "aap");
        HI_WORD_MAP.put("आपका", "aapka");
        HI_WORD_MAP.put("आपकी", "aapki");
        HI_WORD_MAP.put("आपके", "aapke");
        HI_WORD_MAP.put("आपको", "aapko");
        HI_WORD_MAP.put("यह", "yeh");
        HI_WORD_MAP.put("ये", "ye");
        HI_WORD_MAP.put("वह", "woh");
        HI_WORD_MAP.put("वो", "woh");
        HI_WORD_MAP.put("उसका", "uska");
        HI_WORD_MAP.put("उसकी", "uski");
        HI_WORD_MAP.put("उसके", "uske");
        HI_WORD_MAP.put("उसे", "use");
        HI_WORD_MAP.put("उसको", "usko");
        HI_WORD_MAP.put("उनका", "unka");
        HI_WORD_MAP.put("उनकी", "unki");
        HI_WORD_MAP.put("उनके", "unke");
        HI_WORD_MAP.put("उन्हें", "unhein");
        HI_WORD_MAP.put("इसका", "iska");
        HI_WORD_MAP.put("इसकी", "iski");
        HI_WORD_MAP.put("इसके", "iske");
        HI_WORD_MAP.put("इसे", "ise");
        HI_WORD_MAP.put("इसको", "isko");
        HI_WORD_MAP.put("सब", "sab");
        HI_WORD_MAP.put("सभी", "sabhi");
        HI_WORD_MAP.put("सबको", "sabko");
        HI_WORD_MAP.put("कुछ", "kuch");
        HI_WORD_MAP.put("कोई", "koi");
        HI_WORD_MAP.put("किसी", "kisi");
        HI_WORD_MAP.put("खुद", "khud");
        HI_WORD_MAP.put("अपना", "apna");
        HI_WORD_MAP.put("अपनी", "apni");
        HI_WORD_MAP.put("अपने", "apne");
        // Postpositions & conjunctions
        HI_WORD_MAP.put("का", "ka");
        HI_WORD_MAP.put("की", "ki");
        HI_WORD_MAP.put("के", "ke");
        HI_WORD_MAP.put("को", "ko");
        HI_WORD_MAP.put("से", "se");
        HI_WORD_MAP.put("में", "mein");
        HI_WORD_MAP.put("मे", "mein");
        HI_WORD_MAP.put("पर", "par");
        HI_WORD_MAP.put("पे", "pe");
        HI_WORD_MAP.put("ने", "ne");
        HI_WORD_MAP.put("तक", "tak");
        HI_WORD_MAP.put("लिए", "liye");
        HI_WORD_MAP.put("लिये", "liye");
        HI_WORD_MAP.put("साथ", "saath");
        HI_WORD_MAP.put("पास", "paas");
        HI_WORD_MAP.put("बाद", "baad");
        HI_WORD_MAP.put("पहले", "pehle");
        HI_WORD_MAP.put("बिना", "bina");
        HI_WORD_MAP.put("बारे", "baare");
        HI_WORD_MAP.put("ऊपर", "upar");
        HI_WORD_MAP.put("नीचे", "neeche");
        HI_WORD_MAP.put("अंदर", "andar");
        HI_WORD_MAP.put("बाहर", "bahar");
        HI_WORD_MAP.put("सामने", "saamne");
        HI_WORD_MAP.put("पीछे", "peeche");
        HI_WORD_MAP.put("और", "aur");
        HI_WORD_MAP.put("या", "ya");
        HI_WORD_MAP.put("लेकिन", "lekin");
        HI_WORD_MAP.put("मगर", "magar");
        HI_WORD_MAP.put("क्योंकि", "kyunki");
        HI_WORD_MAP.put("क्यूंकि", "kyunki");
        HI_WORD_MAP.put("इसलिए", "isliye");
        HI_WORD_MAP.put("अगर", "agar");
        HI_WORD_MAP.put("तो", "toh");
        HI_WORD_MAP.put("भी", "bhi");
        HI_WORD_MAP.put("ही", "hi");
        HI_WORD_MAP.put("मतलब", "matlab");
        HI_WORD_MAP.put("यानी", "yaani");
        HI_WORD_MAP.put("कि", "ki");
        // Auxiliaries & negation
        HI_WORD_MAP.put("है", "hai");
        HI_WORD_MAP.put("हैं", "hain");
        HI_WORD_MAP.put("हूँ", "hoon");
        HI_WORD_MAP.put("हूं", "hoon");
        HI_WORD_MAP.put("हो", "ho");
        HI_WORD_MAP.put("था", "tha");
        HI_WORD_MAP.put("थी", "thi");
        HI_WORD_MAP.put("थे", "the");
        HI_WORD_MAP.put("होगा", "hoga");
        HI_WORD_MAP.put("होगी", "hogi");
        HI_WORD_MAP.put("होंगे", "honge");
        HI_WORD_MAP.put("हाँ", "haan");
        HI_WORD_MAP.put("हां", "haan");
        HI_WORD_MAP.put("नहीं", "nahi");
        HI_WORD_MAP.put("नही", "nahi");
        HI_WORD_MAP.put("ना", "na");
        HI_WORD_MAP.put("मत", "mat");
        HI_WORD_MAP.put("जी", "ji");
        // Question words
        HI_WORD_MAP.put("क्या", "kya");
        HI_WORD_MAP.put("कैसे", "kaise");
        HI_WORD_MAP.put("कैसा", "kaisa");
        HI_WORD_MAP.put("कैसी", "kaisi");
        HI_WORD_MAP.put("कहाँ", "kahan");
        HI_WORD_MAP.put("कहां", "kahan");
        HI_WORD_MAP.put("कब", "kab");
        HI_WORD_MAP.put("क्यों", "kyun");
        HI_WORD_MAP.put("क्यूं", "kyun");
        HI_WORD_MAP.put("कौन", "kaun");
        HI_WORD_MAP.put("कितना", "kitna");
        HI_WORD_MAP.put("कितने", "kitne");
        HI_WORD_MAP.put("कितनी", "kitni");
        HI_WORD_MAP.put("किधर", "kidhar");
        HI_WORD_MAP.put("किसको", "kisko");
        HI_WORD_MAP.put("किसके", "kiske");
        // Verbs
        HI_WORD_MAP.put("कर", "kar");
        HI_WORD_MAP.put("करना", "karna");
        HI_WORD_MAP.put("करनी", "karni");
        HI_WORD_MAP.put("करने", "karne");
        HI_WORD_MAP.put("करता", "karta");
        HI_WORD_MAP.put("करती", "karti");
        HI_WORD_MAP.put("करते", "karte");
        HI_WORD_MAP.put("करो", "karo");
        HI_WORD_MAP.put("करें", "karein");
        HI_WORD_MAP.put("करूँगा", "karunga");
        HI_WORD_MAP.put("करूंगा", "karunga");
        HI_WORD_MAP.put("करूंगी", "karungi");
        HI_WORD_MAP.put("किया", "kiya");
        HI_WORD_MAP.put("किये", "kiye");
        HI_WORD_MAP.put("किए", "kiye");
        HI_WORD_MAP.put("रहा", "raha");
        HI_WORD_MAP.put("रही", "rahi");
        HI_WORD_MAP.put("रहे", "rahe");
        HI_WORD_MAP.put("गया", "gaya");
        HI_WORD_MAP.put("गई", "gayi");
        HI_WORD_MAP.put("गए", "gaye");
        HI_WORD_MAP.put("जाना", "jaana");
        HI_WORD_MAP.put("जाओ", "jao");
        HI_WORD_MAP.put("जा", "ja");
        HI_WORD_MAP.put("जाऊंगा", "jaunga");
        HI_WORD_MAP.put("जाएगा", "jayega");
        HI_WORD_MAP.put("आना", "aana");
        HI_WORD_MAP.put("आओ", "aao");
        HI_WORD_MAP.put("आया", "aaya");
        HI_WORD_MAP.put("आई", "aayi");
        HI_WORD_MAP.put("आए", "aaye");
        HI_WORD_MAP.put("आएगा", "aayega");
        HI_WORD_MAP.put("आऊंगा", "aaunga");
        HI_WORD_MAP.put("मिलना", "milna");
        HI_WORD_MAP.put("मिलते", "milte");
        HI_WORD_MAP.put("मिला", "mila");
        HI_WORD_MAP.put("मिली", "mili");
        HI_WORD_MAP.put("देना", "dena");
        HI_WORD_MAP.put("दो", "do");
        HI_WORD_MAP.put("दिया", "diya");
        HI_WORD_MAP.put("लेना", "lena");
        HI_WORD_MAP.put("लो", "lo");
        HI_WORD_MAP.put("लिया", "liya");
        HI_WORD_MAP.put("बोलना", "bolna");
        HI_WORD_MAP.put("बोलो", "bolo");
        HI_WORD_MAP.put("बोला", "bola");
        HI_WORD_MAP.put("कहना", "kehna");
        HI_WORD_MAP.put("कहा", "kaha");
        HI_WORD_MAP.put("सुनो", "suno");
        HI_WORD_MAP.put("सुना", "suna");
        HI_WORD_MAP.put("देखो", "dekho");
        HI_WORD_MAP.put("देखा", "dekha");
        HI_WORD_MAP.put("देखना", "dekhna");
        HI_WORD_MAP.put("बताओ", "batao");
        HI_WORD_MAP.put("बताना", "batana");
        HI_WORD_MAP.put("बताया", "bataya");
        HI_WORD_MAP.put("भेजो", "bhejo");
        HI_WORD_MAP.put("भेज", "bhej");
        HI_WORD_MAP.put("भेजा", "bheja");
        HI_WORD_MAP.put("भेजना", "bhejna");
        HI_WORD_MAP.put("रुको", "ruko");
        HI_WORD_MAP.put("रुक", "ruk");
        HI_WORD_MAP.put("चलो", "chalo");
        HI_WORD_MAP.put("चलते", "chalte");
        HI_WORD_MAP.put("चल", "chal");
        HI_WORD_MAP.put("लिखो", "likho");
        HI_WORD_MAP.put("लिखा", "likha");
        HI_WORD_MAP.put("पता", "pata");
        HI_WORD_MAP.put("चाहिए", "chahiye");
        HI_WORD_MAP.put("चाहते", "chahte");
        HI_WORD_MAP.put("चाहता", "chahta");
        HI_WORD_MAP.put("लगता", "lagta");
        HI_WORD_MAP.put("लगती", "lagti");
        HI_WORD_MAP.put("लगा", "laga");
        HI_WORD_MAP.put("समझ", "samajh");
        HI_WORD_MAP.put("समझा", "samjha");
        HI_WORD_MAP.put("भूल", "bhool");
        HI_WORD_MAP.put("याद", "yaad");
        HI_WORD_MAP.put("खाया", "khaya");
        HI_WORD_MAP.put("खाना", "khana");
        HI_WORD_MAP.put("पीना", "peena");
        HI_WORD_MAP.put("सोना", "sona");
        HI_WORD_MAP.put("उठना", "uthna");
        HI_WORD_MAP.put("पहुंच", "pahunch");
        HI_WORD_MAP.put("पहुंचा", "pahuncha");
        HI_WORD_MAP.put("होता", "hota");
        HI_WORD_MAP.put("होती", "hoti");
        HI_WORD_MAP.put("होते", "hote");
        HI_WORD_MAP.put("हुआ", "hua");
        HI_WORD_MAP.put("हुई", "hui");
        HI_WORD_MAP.put("हुए", "hue");
        HI_WORD_MAP.put("सकता", "sakta");
        HI_WORD_MAP.put("सकती", "sakti");
        HI_WORD_MAP.put("सकते", "sakte");
        HI_WORD_MAP.put("रखो", "rakho");
        HI_WORD_MAP.put("रखना", "rakhna");
        // Adjectives, adverbs, time & everyday nouns
        HI_WORD_MAP.put("अच्छा", "accha");
        HI_WORD_MAP.put("अच्छी", "acchi");
        HI_WORD_MAP.put("अच्छे", "acche");
        HI_WORD_MAP.put("ठीक", "theek");
        HI_WORD_MAP.put("बढ़िया", "badhiya");
        HI_WORD_MAP.put("बहुत", "bahut");
        HI_WORD_MAP.put("ज़्यादा", "zyada");
        HI_WORD_MAP.put("ज्यादा", "zyada");
        HI_WORD_MAP.put("कम", "kam");
        HI_WORD_MAP.put("थोड़ा", "thoda");
        HI_WORD_MAP.put("थोड़ी", "thodi");
        HI_WORD_MAP.put("जल्दी", "jaldi");
        HI_WORD_MAP.put("धीरे", "dheere");
        HI_WORD_MAP.put("सही", "sahi");
        HI_WORD_MAP.put("गलत", "galat");
        HI_WORD_MAP.put("पक्का", "pakka");
        HI_WORD_MAP.put("जरूर", "zaroor");
        HI_WORD_MAP.put("ज़रूर", "zaroor");
        HI_WORD_MAP.put("बिल्कुल", "bilkul");
        HI_WORD_MAP.put("शायद", "shayad");
        HI_WORD_MAP.put("बस", "bas");
        HI_WORD_MAP.put("सिर्फ", "sirf");
        HI_WORD_MAP.put("अरे", "arre");
        HI_WORD_MAP.put("वाह", "wah");
        HI_WORD_MAP.put("सच", "sach");
        HI_WORD_MAP.put("फिर", "phir");
        HI_WORD_MAP.put("अभी", "abhi");
        HI_WORD_MAP.put("अब", "ab");
        HI_WORD_MAP.put("आज", "aaj");
        HI_WORD_MAP.put("कल", "kal");
        HI_WORD_MAP.put("परसों", "parso");
        HI_WORD_MAP.put("परसो", "parso");
        HI_WORD_MAP.put("सुबह", "subah");
        HI_WORD_MAP.put("शाम", "shaam");
        HI_WORD_MAP.put("दोपहर", "dopahar");
        HI_WORD_MAP.put("रात", "raat");
        HI_WORD_MAP.put("दिन", "din");
        HI_WORD_MAP.put("बजे", "baje");
        HI_WORD_MAP.put("वक्त", "waqt");
        HI_WORD_MAP.put("भाई", "bhai");
        HI_WORD_MAP.put("भैया", "bhaiya");
        HI_WORD_MAP.put("यार", "yaar");
        HI_WORD_MAP.put("दोस्त", "dost");
        HI_WORD_MAP.put("दीदी", "didi");
        HI_WORD_MAP.put("मम्मी", "mummy");
        HI_WORD_MAP.put("पापा", "papa");
        HI_WORD_MAP.put("घर", "ghar");
        HI_WORD_MAP.put("काम", "kaam");
        HI_WORD_MAP.put("बात", "baat");
        HI_WORD_MAP.put("चीज़", "cheez");
        HI_WORD_MAP.put("चीज", "cheez");
        HI_WORD_MAP.put("जगह", "jagah");
        HI_WORD_MAP.put("पैसे", "paise");
        HI_WORD_MAP.put("पैसा", "paisa");
        HI_WORD_MAP.put("रुपये", "rupees");
        HI_WORD_MAP.put("रुपए", "rupees");
        HI_WORD_MAP.put("रुपया", "rupee");
        HI_WORD_MAP.put("चाय", "chai");
        HI_WORD_MAP.put("पानी", "paani");
        HI_WORD_MAP.put("नाश्ता", "nashta");
        HI_WORD_MAP.put("बिरयानी", "biryani");
        HI_WORD_MAP.put("गाड़ी", "gaadi");
        HI_WORD_MAP.put("रास्ता", "raasta");
        HI_WORD_MAP.put("दुकान", "dukaan");
        HI_WORD_MAP.put("बाज़ार", "bazaar");
        HI_WORD_MAP.put("बाजार", "bazaar");
        HI_WORD_MAP.put("नमस्ते", "namaste");
        HI_WORD_MAP.put("शुक्रिया", "shukriya");
        HI_WORD_MAP.put("धन्यवाद", "dhanyavaad");
        HI_WORD_MAP.put("सवाल", "sawaal");
        HI_WORD_MAP.put("जवाब", "jawaab");
        HI_WORD_MAP.put("हाल", "haal");
        HI_WORD_MAP.put("खबर", "khabar");
        HI_WORD_MAP.put("एक", "ek");
        HI_WORD_MAP.put("दो", "do");
        HI_WORD_MAP.put("तीन", "teen");
        HI_WORD_MAP.put("चार", "char");
        HI_WORD_MAP.put("पांच", "5");
        HI_WORD_MAP.put("पाँच", "5");
        HI_WORD_MAP.put("दस", "10");
        HI_WORD_MAP.put("बीस", "20");
        HI_WORD_MAP.put("सौ", "100");
        // English loanwords written in Devanagari by Hindi ASR
        HI_WORD_MAP.put("मीटिंग", "meeting");
        HI_WORD_MAP.put("मैसेज", "message");
        HI_WORD_MAP.put("कॉल", "call");
        HI_WORD_MAP.put("ऑफिस", "office");
        HI_WORD_MAP.put("फोन", "phone");
        HI_WORD_MAP.put("फ़ोन", "phone");
        HI_WORD_MAP.put("प्रोजेक्ट", "project");
        HI_WORD_MAP.put("ईमेल", "email");
        HI_WORD_MAP.put("मेल", "mail");
        HI_WORD_MAP.put("व्हाट्सएप", "WhatsApp");
        HI_WORD_MAP.put("व्हाट्सऐप", "WhatsApp");
        HI_WORD_MAP.put("टाइम", "time");
        HI_WORD_MAP.put("लेट", "late");
        HI_WORD_MAP.put("सॉरी", "sorry");
        HI_WORD_MAP.put("थैंक्स", "thanks");
        HI_WORD_MAP.put("थैंक", "thank");
        HI_WORD_MAP.put("हैलो", "hello");
        HI_WORD_MAP.put("हेलो", "hello");
        HI_WORD_MAP.put("हाय", "hi");
        HI_WORD_MAP.put("बाय", "bye");
        HI_WORD_MAP.put("प्लीज", "please");
        HI_WORD_MAP.put("प्लीज़", "please");
        HI_WORD_MAP.put("ओके", "ok");
        HI_WORD_MAP.put("वीडियो", "video");
        HI_WORD_MAP.put("फोटो", "photo");
        HI_WORD_MAP.put("टिकट", "ticket");
        HI_WORD_MAP.put("बिल", "bill");
        HI_WORD_MAP.put("अपडेट", "update");
        HI_WORD_MAP.put("लिंक", "link");
        HI_WORD_MAP.put("फाइल", "file");
        HI_WORD_MAP.put("फ़ाइल", "file");
        HI_WORD_MAP.put("चेक", "check");
        HI_WORD_MAP.put("सेंड", "send");
        HI_WORD_MAP.put("शेयर", "share");
        HI_WORD_MAP.put("कैंसल", "cancel");
        HI_WORD_MAP.put("कन्फर्म", "confirm");
        HI_WORD_MAP.put("प्लान", "plan");
        HI_WORD_MAP.put("रेडी", "ready");
        HI_WORD_MAP.put("बिजी", "busy");
        HI_WORD_MAP.put("बिज़ी", "busy");
        HI_WORD_MAP.put("फ्री", "free");
        HI_WORD_MAP.put("फ़्री", "free");
        HI_WORD_MAP.put("ब्रो", "bro");
        HI_WORD_MAP.put("बॉस", "boss");
        HI_WORD_MAP.put("टीम", "team");
        HI_WORD_MAP.put("क्लाइंट", "client");
        HI_WORD_MAP.put("रिपोर्ट", "report");
        HI_WORD_MAP.put("डॉक्यूमेंट", "document");
        HI_WORD_MAP.put("नंबर", "number");
        HI_WORD_MAP.put("ग्रुप", "group");
        HI_WORD_MAP.put("चैट", "chat");
        HI_WORD_MAP.put("लोकेशन", "location");
        HI_WORD_MAP.put("ट्रैफिक", "traffic");
        HI_WORD_MAP.put("ऑर्डर", "order");
        HI_WORD_MAP.put("डिलीवरी", "delivery");
        HI_WORD_MAP.put("पेमेंट", "payment");
        HI_WORD_MAP.put("मिनट", "minutes");
        HI_WORD_MAP.put("घंटे", "hours");
        HI_WORD_MAP.put("घंटा", "hour");
        HI_WORD_MAP.put("प्रॉब्लम", "problem");
        HI_WORD_MAP.put("टेंशन", "tension");
        HI_WORD_MAP.put("पार्टी", "party");
        HI_WORD_MAP.put("लंच", "lunch");
        HI_WORD_MAP.put("डिनर", "dinner");
        HI_WORD_MAP.put("ब्रेकफास्ट", "breakfast");
        HI_WORD_MAP.put("मूवी", "movie");
        HI_WORD_MAP.put("गेम", "game");
        HI_WORD_MAP.put("ऑनलाइन", "online");
        HI_WORD_MAP.put("ऑफलाइन", "offline");
        HI_WORD_MAP.put("कॉफी", "coffee");
        HI_WORD_MAP.put("कॉफ़ी", "coffee");
        HI_WORD_MAP.put("इंटरनेट", "internet");
        HI_WORD_MAP.put("वाईफाई", "WiFi");
        HI_WORD_MAP.put("चार्जर", "charger");
        HI_WORD_MAP.put("बैटरी", "battery");
        HI_WORD_MAP.put("स्क्रीन", "screen");
        HI_WORD_MAP.put("लैपटॉप", "laptop");
        HI_WORD_MAP.put("ट्रेन", "train");
        HI_WORD_MAP.put("फ्लाइट", "flight");
        HI_WORD_MAP.put("कैब", "cab");
        HI_WORD_MAP.put("मेट्रो", "metro");
        HI_WORD_MAP.put("होटल", "hotel");
        HI_WORD_MAP.put("कॉलेज", "college");
        HI_WORD_MAP.put("स्कूल", "school");
        HI_WORD_MAP.put("एग्जाम", "exam");
        HI_WORD_MAP.put("क्लास", "class");
        HI_WORD_MAP.put("बर्थडे", "birthday");
        HI_WORD_MAP.put("संडे", "Sunday");
        HI_WORD_MAP.put("मंडे", "Monday");
        HI_WORD_MAP.put("ट्यूसडे", "Tuesday");
        HI_WORD_MAP.put("वेडनेसडे", "Wednesday");
        HI_WORD_MAP.put("थर्सडे", "Thursday");
        HI_WORD_MAP.put("फ्राइडे", "Friday");
        HI_WORD_MAP.put("सैटरडे", "Saturday");
        HI_WORD_MAP.put("गुड", "good");
        HI_WORD_MAP.put("मॉर्निंग", "morning");
        HI_WORD_MAP.put("नाइट", "night");
        HI_WORD_MAP.put("इवनिंग", "evening");
        HI_WORD_MAP.put("आफ्टरनून", "afternoon");
        HI_WORD_MAP.put("कॉमा", "comma");
        HI_WORD_MAP.put("लाइन", "line");
        HI_WORD_MAP.put("नई", "new");
        HI_WORD_MAP.put("नया", "new");
        HI_WORD_MAP.put("पैराग्राफ", "paragraph");
        HI_WORD_MAP.put("पूर्ण", "poorna");
        HI_WORD_MAP.put("विराम", "viram");
        // Clean Hinglish slang
        HI_WORD_MAP.put("जुगाड़", "jugaad");
        HI_WORD_MAP.put("जुगाड", "jugaad");
        HI_WORD_MAP.put("बिंदास", "bindaas");
        HI_WORD_MAP.put("मस्त", "mast");
        HI_WORD_MAP.put("झकास", "jhakaas");
        HI_WORD_MAP.put("बवाल", "bawaal");
        HI_WORD_MAP.put("गज़ब", "gazab");
        HI_WORD_MAP.put("गजब", "gazab");
        HI_WORD_MAP.put("खतरनाक", "khatarnak");
        HI_WORD_MAP.put("फोडू", "fodu");
        HI_WORD_MAP.put("टाइमपास", "timepass");
        HI_WORD_MAP.put("बकवास", "bakwas");
        HI_WORD_MAP.put("फंडा", "funda");
        HI_WORD_MAP.put("मचा", "macha");
    }

    // Rule-based Devanagari fallback tables
    private static final Map<Character, String> DEVA_CONS = new HashMap<>();
    static {
        DEVA_CONS.put('क', "k"); DEVA_CONS.put('ख', "kh"); DEVA_CONS.put('ग', "g"); DEVA_CONS.put('घ', "gh"); DEVA_CONS.put('ङ', "ng");
        DEVA_CONS.put('च', "ch"); DEVA_CONS.put('छ', "chh"); DEVA_CONS.put('ज', "j"); DEVA_CONS.put('झ', "jh"); DEVA_CONS.put('ञ', "ny");
        DEVA_CONS.put('ट', "t"); DEVA_CONS.put('ठ', "th"); DEVA_CONS.put('ड', "d"); DEVA_CONS.put('ढ', "dh"); DEVA_CONS.put('ण', "n");
        DEVA_CONS.put('त', "t"); DEVA_CONS.put('थ', "th"); DEVA_CONS.put('द', "d"); DEVA_CONS.put('ध', "dh"); DEVA_CONS.put('न', "n");
        DEVA_CONS.put('प', "p"); DEVA_CONS.put('फ', "ph"); DEVA_CONS.put('ब', "b"); DEVA_CONS.put('भ', "bh"); DEVA_CONS.put('म', "m");
        DEVA_CONS.put('य', "y"); DEVA_CONS.put('र', "r"); DEVA_CONS.put('ल', "l"); DEVA_CONS.put('व', "v");
        DEVA_CONS.put('श', "sh"); DEVA_CONS.put('ष', "sh"); DEVA_CONS.put('स', "s"); DEVA_CONS.put('ह', "h");
        DEVA_CONS.put('ळ', "l");
        DEVA_CONS.put('क़', "q"); DEVA_CONS.put('ख़', "kh"); DEVA_CONS.put('ग़', "g"); DEVA_CONS.put('ज़', "z");
        DEVA_CONS.put('ड़', "d"); DEVA_CONS.put('ढ़', "dh"); DEVA_CONS.put('फ़', "f");
    }

    private static final Map<Character, String> DEVA_VOWEL = new HashMap<>();
    static {
        DEVA_VOWEL.put('अ', "a"); DEVA_VOWEL.put('आ', "aa"); DEVA_VOWEL.put('इ', "i"); DEVA_VOWEL.put('ई', "ee");
        DEVA_VOWEL.put('उ', "u"); DEVA_VOWEL.put('ऊ', "oo"); DEVA_VOWEL.put('ऋ', "ri"); DEVA_VOWEL.put('ए', "e");
        DEVA_VOWEL.put('ऐ', "ai"); DEVA_VOWEL.put('ओ', "o"); DEVA_VOWEL.put('औ', "au");
        DEVA_VOWEL.put('ऑ', "o"); DEVA_VOWEL.put('ऍ', "e");
    }

    private static final Map<Character, String> DEVA_MATRA = new HashMap<>();
    static {
        DEVA_MATRA.put('ा', "aa"); DEVA_MATRA.put('ि', "i"); DEVA_MATRA.put('ी', "ee");
        DEVA_MATRA.put('ु', "u"); DEVA_MATRA.put('ू', "oo"); DEVA_MATRA.put('ृ', "ri");
        DEVA_MATRA.put('े', "e"); DEVA_MATRA.put('ै', "ai"); DEVA_MATRA.put('ो', "o");
        DEVA_MATRA.put('ौ', "au"); DEVA_MATRA.put('ॉ', "o"); DEVA_MATRA.put('ॅ', "e");
    }

    private static final Set<String> HINDI_REDUPS = new HashSet<>(Arrays.asList(
        "dheere", "chalte", "kabhi", "bar", "baar", "ghar", "thoda", "thode", "thodi",
        "alag", "ek", "pal", "din", "saal", "raat", "subah", "shaam", "chhota", "chhoti",
        "bada", "badi", "bade", "jaldi", "haan", "nahi", "accha", "theek", "sun", "suno",
        "ruko", "bhai", "yaar", "aah", "ha", "very", "so", "really", "bye"
    ));

    private static final Set<String> DAYS = new HashSet<>(Arrays.asList(
        "monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday",
        "mon", "tue", "wed", "thu", "fri", "sat", "sun",
        "today", "tomorrow", "yesterday", "tonight", "aaj", "kal", "parso",
        "morning", "afternoon", "evening", "night", "subah", "shaam", "raat", "dopahar"
    ));

    private static final Set<String> EN_QUESTIONS = new HashSet<>(Arrays.asList(
        "what", "what's", "why", "when", "where", "where's", "who", "who's", "whom", "whose",
        "which", "how", "how's", "can", "could", "would", "should", "is", "are", "am", "was",
        "were", "do", "does", "did", "will", "won't", "can't", "haven't", "hasn't", "didn't", "isn't", "aren't"
    ));

    private static final Set<String> HI_QUESTIONS = new HashSet<>(Arrays.asList(
        "kya", "kab", "kahan", "kaha", "kaise", "kaisa", "kaisi", "kyun", "kyu",
        "kaun", "kitna", "kitne", "kitni", "kidhar", "kisko", "kiske"
    ));

    private static final Map<String, String> WORD_NUM = new HashMap<>();
    static {
        WORD_NUM.put("zero", "0"); WORD_NUM.put("one", "1"); WORD_NUM.put("two", "2");
        WORD_NUM.put("three", "3"); WORD_NUM.put("four", "4"); WORD_NUM.put("five", "5");
        WORD_NUM.put("six", "6"); WORD_NUM.put("seven", "7"); WORD_NUM.put("eight", "8");
        WORD_NUM.put("nine", "9"); WORD_NUM.put("ten", "10"); WORD_NUM.put("eleven", "11");
        WORD_NUM.put("twelve", "12"); WORD_NUM.put("fifteen", "15"); WORD_NUM.put("twenty", "20");
        WORD_NUM.put("thirty", "30"); WORD_NUM.put("forty", "40"); WORD_NUM.put("fifty", "50");
        WORD_NUM.put("hundred", "100");
    }

    private static final Map<String, String> FORMAL_EXPAND = new LinkedHashMap<>();
    static {
        FORMAL_EXPAND.put("pls", "please");
        FORMAL_EXPAND.put("plz", "please");
        FORMAL_EXPAND.put("u", "you");
        FORMAL_EXPAND.put("ur", "your");
        FORMAL_EXPAND.put("msg", "message");
        FORMAL_EXPAND.put("im", "I'm");
        FORMAL_EXPAND.put("dont", "don't");
        FORMAL_EXPAND.put("cant", "can't");
        FORMAL_EXPAND.put("wont", "won't");
        FORMAL_EXPAND.put("didnt", "didn't");
        FORMAL_EXPAND.put("isnt", "isn't");
        FORMAL_EXPAND.put("arent", "aren't");
        FORMAL_EXPAND.put("thx", "thanks");
        FORMAL_EXPAND.put("tnx", "thanks");
        FORMAL_EXPAND.put("btw", "by the way");
        FORMAL_EXPAND.put("fyi", "for your information");
        FORMAL_EXPAND.put("asap", "as soon as possible");
        FORMAL_EXPAND.put("ok", "okay");
        FORMAL_EXPAND.put("tmrw", "tomorrow");
    }

    private static final Pattern BACKTRACK_RE = Pattern.compile(
        "(?i)(?:(?<=\\s)|^)("
        + "(?:₹?\\d{1,4}(?::\\d{2})?(?:\\.\\d{1,2})?|one|two|three|four|five|six|seven|eight|nine|ten|eleven|twelve|[a-z]+)"
        + "(?:\\s+(?:am|pm|a\\.m\\.|p\\.m\\.|baje|rupees|rs|percent|minutes|mins|hours))?"
        + ")"
        + "\\s+(?:actually|no\\s+wait|wait\\s+no|sorry\\s+make\\s+that|make\\s+that|i\\s+mean|nahi)\\s+"
        + "("
        + "(?:₹?\\d{1,4}(?::\\d{2})?(?:\\.\\d{1,2})?|one|two|three|four|five|six|seven|eight|nine|ten|eleven|twelve|[a-z]+)"
        + "(?:\\s+(?:am|pm|a\\.m\\.|p\\.m\\.|baje|rupees|rs|percent|minutes|mins|hours))?"
        + ")(?=\\s|$|[.,!?;])"
    );

    public static String process(String raw, String langMode, String style, boolean cleanFillers, boolean autoPunct) {
        if (raw == null) return "";
        String s = raw.trim().replaceAll("[ \\t\\x0B\\f\\r]+", " ");
        if (s.isEmpty()) return "";

        String mode = (langMode == null || langMode.isEmpty()) ? "hinglish" : langMode;
        String st = (style == null || style.isEmpty()) ? "polish" : style;

        // 1. Convert Devanagari words -> natural Roman Hinglish (skip when native "hi" mode)
        if (!"hi".equals(mode) && containsDevanagari(s)) {
            s = transliterateText(s);
        }

        // 2. Spoken punctuation & newline commands (English + Hindi/Hinglish)
        s = applySpokenCommands(s);

        // 3. Normalize spoken time / numbers early so backtrack sees "5 pm" / "6 pm" consistently
        s = normalizeNumbersAndCurrency(s);

        // 4. Clean fillers BEFORE backtrack where fillers sit next to triggers
        if (cleanFillers) {
            s = removeFillersAndStutters(s);
        }

        // 5. Wispr-style self-correction backtrack cleanup ("5 actually 6 pm" -> "6 pm")
        s = applyBacktracks(s);

        // 6. Re-normalize currency/time if backtrack exposed new adjacency (e.g. "500 actually 600 rupees")
        s = normalizeNumbersAndCurrency(s);

        // 7. Re-clean accidental punctuation spacing
        s = cleanPunctSpacing(s);
        if (s.isEmpty()) return "";

        // 8. Universal grammar, contractions, article & proper-noun polish (skips pure Devanagari)
        if (autoPunct && !"hi".equals(mode)) {
            s = applyGrammarAndContractions(s, "chat".equals(st));
        }

        // 9. Formal shorthand expansion
        if ("formal".equals(st)) {
            s = applyFormalExpansions(s);
        }

        // 10. Bullets mode splits into concise "- " lines
        if ("bullets".equals(st)) {
            return formatBullets(s, autoPunct);
        }

        // 11. Casing & smart auto-punctuation
        if (autoPunct) {
            s = fixStandaloneI(s);
            s = capitalizeSentences(s);
            s = ensureTerminalPunct(s, "chat".equals(st));
        } else if ("chat".equals(st)) {
            s = fixStandaloneI(s);
        }

        return s.trim();
    }

    public static boolean containsDevanagari(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '\u0900' && c <= '\u097F') return true;
        }
        return false;
    }

    private static String transliterateText(String s) {
        // Also replace Devanagari danda with period
        s = s.replace("।", ".").replace("॥", ".");
        StringBuilder out = new StringBuilder(s.length() + 16);
        int n = s.length();
        int i = 0;
        while (i < n) {
            char c = s.charAt(i);
            if (c >= '\u0900' && c <= '\u097F') {
                int j = i;
                while (j < n && s.charAt(j) >= '\u0900' && s.charAt(j) <= '\u097F') j++;
                String word = s.substring(i, j);
                String mapped = HI_WORD_MAP.get(word);
                out.append(mapped != null ? mapped : transliterateDevaWord(word));
                i = j;
            } else {
                out.append(c);
                i++;
            }
        }
        return out.toString();
    }

    /** Rule-based phonetic Devanagari -> Roman Hinglish with word-final schwa deletion. */
    private static String transliterateDevaWord(String word) {
        StringBuilder sb = new StringBuilder(word.length() * 2);
        int n = word.length();
        for (int i = 0; i < n; i++) {
            char c = word.charAt(i);
            // Combine consonant + nukta when present
            if (i + 1 < n && word.charAt(i + 1) == '\u093C') {
                char nukta = combineNukta(c);
                String cons = DEVA_CONS.get(nukta);
                if (cons != null) {
                    i++;
                    sb.append(cons);
                    if (i + 1 < n) {
                        char nx = word.charAt(i + 1);
                        if (nx == '्') { i++; }
                        else if (DEVA_MATRA.containsKey(nx)) { sb.append(DEVA_MATRA.get(nx)); i++; }
                        else if (nx != 'ं' && nx != 'ँ' && nx != 'ः') { sb.append('a'); }
                    }
                    continue;
                }
            }
            if (DEVA_VOWEL.containsKey(c)) {
                sb.append(DEVA_VOWEL.get(c));
            } else if (DEVA_CONS.containsKey(c)) {
                sb.append(DEVA_CONS.get(c));
                if (i + 1 < n) {
                    char nx = word.charAt(i + 1);
                    if (nx == '्') {
                        i++; // halant suppresses inherent 'a'
                    } else if (DEVA_MATRA.containsKey(nx)) {
                        sb.append(DEVA_MATRA.get(nx));
                        i++;
                    } else if (nx == 'ं' || nx == 'ँ') {
                        sb.append("an");
                        i++;
                    } else if (nx == 'ः') {
                        sb.append("ah");
                        i++;
                    } else {
                        sb.append('a');
                    }
                }
                // Word-final consonant drops inherent schwa in conversational Hinglish
            } else if (DEVA_MATRA.containsKey(c)) {
                sb.append(DEVA_MATRA.get(c));
            } else if (c == 'ं' || c == 'ँ') {
                sb.append('n');
            } else if (c == 'ः') {
                sb.append('h');
            } else if (c == '्' || c == '\u093C') {
                // skip stray virama/nukta
            } else if (c >= '०' && c <= '९') {
                sb.append((char) ('0' + (c - '०')));
            }
        }
        return sb.toString();
    }

    private static char combineNukta(char base) {
        switch (base) {
            case 'क': return 'क़';
            case 'ख': return 'ख़';
            case 'ग': return 'ग़';
            case 'ज': return 'ज़';
            case 'ड': return 'ड़';
            case 'ढ': return 'ढ़';
            case 'फ': return 'फ़';
            default: return base;
        }
    }

    private static final Pattern PAT_A_BEFORE_VOWEL = Pattern.compile(
        "(?i)\\ba\\s+([aeiou]\\w*|hour\\w*|honest\\w*|honor\\w*|honour\\w*|otp|sms|mba|faq|html|http|https|led|ngo|xml|sql|ssd|hdd|mri|mp3|rsvp|fbi|nfl|nba|hr)\\b"
    );
    private static final Map<String, String> CONTRACTIONS = new LinkedHashMap<>();
    static {
        CONTRACTIONS.put("im", "I'm");
        CONTRACTIONS.put("dont", "don't");
        CONTRACTIONS.put("cant", "can't");
        CONTRACTIONS.put("wont", "won't");
        CONTRACTIONS.put("didnt", "didn't");
        CONTRACTIONS.put("doesnt", "doesn't");
        CONTRACTIONS.put("isnt", "isn't");
        CONTRACTIONS.put("arent", "aren't");
        CONTRACTIONS.put("wasnt", "wasn't");
        CONTRACTIONS.put("werent", "weren't");
        CONTRACTIONS.put("havent", "haven't");
        CONTRACTIONS.put("hasnt", "hasn't");
        CONTRACTIONS.put("hadnt", "hadn't");
        CONTRACTIONS.put("shouldnt", "shouldn't");
        CONTRACTIONS.put("couldnt", "couldn't");
        CONTRACTIONS.put("wouldnt", "wouldn't");
        CONTRACTIONS.put("youre", "you're");
        CONTRACTIONS.put("theyre", "they're");
        CONTRACTIONS.put("weve", "we've");
        CONTRACTIONS.put("youve", "you've");
        CONTRACTIONS.put("theyve", "they've");
        CONTRACTIONS.put("thats", "that's");
        CONTRACTIONS.put("whats", "what's");
        CONTRACTIONS.put("wheres", "where's");
        CONTRACTIONS.put("heres", "here's");
        CONTRACTIONS.put("theres", "there's");
        CONTRACTIONS.put("hes", "he's");
        CONTRACTIONS.put("shes", "she's");
        CONTRACTIONS.put("alot", "a lot");
        CONTRACTIONS.put("definetly", "definitely");
        CONTRACTIONS.put("thankyou", "thank you");
        CONTRACTIONS.put("noone", "no one");
        CONTRACTIONS.put("aswell", "as well");
        CONTRACTIONS.put("childs", "children");
        CONTRACTIONS.put("peoples", "people");
        CONTRACTIONS.put("informations", "information");
        CONTRACTIONS.put("advices", "advice");
        CONTRACTIONS.put("equipments", "equipment");
        CONTRACTIONS.put("furnitures", "furniture");
        CONTRACTIONS.put("feedbacks", "feedback");
        CONTRACTIONS.put("stuffs", "stuff");
        CONTRACTIONS.put("jugad", "jugaad");
        CONTRACTIONS.put("bindas", "bindaas");
        CONTRACTIONS.put("jhakas", "jhakaas");
        CONTRACTIONS.put("bawal", "bawaal");
        CONTRACTIONS.put("gajab", "gazab");
    }
    private static final Map<String, String> PROPER_NOUNS = new LinkedHashMap<>();
    static {
        PROPER_NOUNS.put("india", "India");
        PROPER_NOUNS.put("delhi", "Delhi");
        PROPER_NOUNS.put("mumbai", "Mumbai");
        PROPER_NOUNS.put("bengaluru", "Bengaluru");
        PROPER_NOUNS.put("bangalore", "Bangalore");
        PROPER_NOUNS.put("hyderabad", "Hyderabad");
        PROPER_NOUNS.put("chennai", "Chennai");
        PROPER_NOUNS.put("kolkata", "Kolkata");
        PROPER_NOUNS.put("pune", "Pune");
        PROPER_NOUNS.put("whatsapp", "WhatsApp");
        PROPER_NOUNS.put("google", "Google");
        PROPER_NOUNS.put("youtube", "YouTube");
        PROPER_NOUNS.put("android", "Android");
        PROPER_NOUNS.put("iphone", "iPhone");
        PROPER_NOUNS.put("monday", "Monday");
        PROPER_NOUNS.put("tuesday", "Tuesday");
        PROPER_NOUNS.put("wednesday", "Wednesday");
        PROPER_NOUNS.put("thursday", "Thursday");
        PROPER_NOUNS.put("friday", "Friday");
        PROPER_NOUNS.put("saturday", "Saturday");
        PROPER_NOUNS.put("sunday", "Sunday");
        PROPER_NOUNS.put("january", "January");
        PROPER_NOUNS.put("february", "February");
        PROPER_NOUNS.put("april", "April");
        PROPER_NOUNS.put("june", "June");
        PROPER_NOUNS.put("july", "July");
        PROPER_NOUNS.put("august", "August");
        PROPER_NOUNS.put("september", "September");
        PROPER_NOUNS.put("october", "October");
        PROPER_NOUNS.put("november", "November");
        PROPER_NOUNS.put("december", "December");
        PROPER_NOUNS.put("diwali", "Diwali");
        PROPER_NOUNS.put("holi", "Holi");
        PROPER_NOUNS.put("eid", "Eid");
    }

    private static String applyGrammarAndContractions(String s, boolean casualChat) {
        // 0. Spoken slang multi-word normalization (global + Hinglish)
        s = s.replaceAll("(?i)\\blow\\s+key\\b", "lowkey");
        s = s.replaceAll("(?i)\\bhigh\\s+key\\b", "highkey");
        s = s.replaceAll("(?i)\\btime\\s+pass\\b", "timepass");
        s = s.replaceAll("(?i)\\bbro\\s+ski\\b", "broski");

        // 1. Universal contractions, spelling & single-word slang fixes
        for (Map.Entry<String, String> e : CONTRACTIONS.entrySet()) {
            s = s.replaceAll("(?i)\\b" + Pattern.quote(e.getKey()) + "\\b", Matcher.quoteReplacement(e.getValue()));
        }

        // 2. Spoken English & en-IN grammar corrections (unambiguous patterns only)
        s = s.replaceAll("(?i)\\bi\\s+(?:is|are)\\b", "I am");
        s = s.replaceAll("(?i)\\bi\\s+am\\s+agree\\b", "I agree");
        s = s.replaceAll("(?i)\\bi\\s+am\\s+came\\b", "I came");
        s = s.replaceAll("(?i)\\bi\\s+seen\\b", "I saw");
        s = s.replaceAll("(?i)\\bi\\s+done\\b", "I did");
        s = s.replaceAll("(?i)\\b(we|they|you)\\s+was\\b", "$1 were");
        s = s.replaceAll("(?i)\\b(he|she|it)\\s+don't\\b", "$1 doesn't");
        s = s.replaceAll("(?i)\\b(could|should|would)\\s+of\\b", "$1've");
        s = s.replaceAll("(?i)\\bcan't\\s+able\\s+to\\b", "can't");
        s = s.replaceAll("(?i)\\bdid\\s+you\\s+went\\b", "did you go");
        s = s.replaceAll("(?i)\\bdidn't\\s+went\\b", "didn't go");
        s = s.replaceAll("(?i)\\bdidn't\\s+came\\b", "didn't come");
        s = s.replaceAll("(?i)\\bdidn't\\s+knew\\b", "didn't know");
        s = s.replaceAll("(?i)\\bdidn't\\s+saw\\b", "didn't see");
        s = s.replaceAll("(?i)\\bdidn't\\s+got\\b", "didn't get");
        s = s.replaceAll("(?i)\\bdidn't\\s+told\\b", "didn't tell");
        s = s.replaceAll("(?i)\\bdidn't\\s+said\\b", "didn't say");
        s = s.replaceAll("(?i)\\b(has|have)\\s+went\\b", "$1 gone");
        s = s.replaceAll("(?i)\\beveryone\\s+are\\b", "everyone is");
        s = s.replaceAll("(?i)\\b(he|she)\\s+have\\b", "$1 has");
        s = s.replaceAll("(?i)\\bmore\\s+(better|easier|faster|bigger|smaller|nicer|simpler)\\b", "$1");
        s = s.replaceAll("(?i)\\bmost\\s+(best|easiest|fastest|biggest|smallest|nicest|simplest)\\b", "$1");
        s = s.replaceAll("(?i)\\b(revert|return)\\s+back\\b", "$1");
        s = s.replaceAll("(?i)\\brepeat\\s+again\\b", "repeat");
        s = s.replaceAll("(?i)\\bdiscuss\\s+about\\b", "discuss");
        s = s.replaceAll("(?i)\\bcope\\s+up\\s+with\\b", "cope with");
        s = s.replaceAll("(?i)\\btoday\\s+morning\\b", "this morning");
        s = s.replaceAll("(?i)\\btoday\\s+night\\b", "tonight");
        s = s.replaceAll("(?i)\\byesterday\\s+night\\b", "last night");
        s = s.replaceAll("(?i)\\binfront\\s+of\\b", "in front of");
        s = s.replaceAll("(?i)\\bloose\\s+(my|your|his|her|our|their)\\b", "lose $1");
        s = s.replaceAll("(?i)\\bto\\s+(much|many)\\b", "too $1");
        s = s.replaceAll("(?i)\\blet\\s+me\\s+to\\s+", "let me ");
        s = s.replaceAll("(?i)\\btheir\\s+(is|are|was|were)\\b", "there $1");
        s = s.replaceAll("(?i)\\btheir\\s+going\\b", "they're going");
        s = s.replaceAll("(?i)\\bthey're\\s+(house|home|car|phone)\\b", "their $1");
        s = s.replaceAll("(?i)\\bits\\s+(a|an|not|going|too|so|very|really|okay|ok|good|great|fine|time|hard|easy|fun|nice|cool|bad|weird|crazy|true|false)\\b", "it's $1");
        s = s.replaceAll("(?i)\\byour\\s+welcome\\b", "you're welcome");
        s = s.replaceAll("(?i)\\byou're\\s+name\\b", "your name");
        if (!casualChat) {
            s = s.replaceAll("(?i)\\bgonna\\b", "going to");
            s = s.replaceAll("(?i)\\bwanna\\b", "want to");
            s = s.replaceAll("(?i)\\bgotta\\b", "got to");
            s = s.replaceAll("(?i)\\bkinda\\b", "kind of");
            s = s.replaceAll("(?i)\\bsorta\\b", "sort of");
        }

        // 3. Smart "a" -> "an" before vowel sounds & vowel-sound acronyms (skipping uni/use/eu/one/uk/url/upi/usb)
        Matcher am = PAT_A_BEFORE_VOWEL.matcher(s);
        StringBuffer sb = new StringBuffer();
        while (am.find()) {
            String next = am.group(1);
            String nl = next.toLowerCase(Locale.ROOT);
            boolean skip = nl.startsWith("uni") || nl.startsWith("use") || nl.startsWith("usu")
                || nl.startsWith("eu") || nl.equals("one") || nl.equals("once")
                || nl.equals("uk") || nl.equals("url") || nl.equals("upi") || nl.equals("usb");
            if (skip) {
                am.appendReplacement(sb, Matcher.quoteReplacement(am.group(0)));
            } else {
                String art = Character.isUpperCase(am.group(0).charAt(0)) ? "An " : "an ";
                am.appendReplacement(sb, Matcher.quoteReplacement(art + next));
            }
        }
        am.appendTail(sb);
        s = sb.toString();

        // 4. Introductory-word comma at sentence start (skips slang/idioms like "No cap", "No way", "Well done", "Okay cool")
        s = s.replaceAll(
            "(?i)(^|(?<=[.!?\\n]\\s))(well|actually|honestly|however|fortunately|unfortunately|yes|no|sorry|okay|ok)(\\s+)(?!(?:cap|way|problem|worries|doubt|wonder|done|said|played|cool|sure|great|thanks|fine|good|bro|bhai|yaar|man|dude|mate|kidding|matter|offense|more|stress|tension|chance|idea|fr|ngl|tbh)\\b)(?=[a-zA-Z'\\d]+\\s+[a-zA-Z'\\d]+)",
            "$1$2,$3"
        );

        // 5. Proper nouns, days, months, festivals & tech brands
        for (Map.Entry<String, String> e : PROPER_NOUNS.entrySet()) {
            s = s.replaceAll("(?i)\\b" + Pattern.quote(e.getKey()) + "\\b", Matcher.quoteReplacement(e.getValue()));
        }
        return s;
    }

    private static final Pattern PAT_TRAILING_PERIOD = Pattern.compile("(?i)^(.*?)(\\S+)\\s+period\\s*$");
    private static final Set<String> PERIOD_NOUN_PREV = new HashSet<>(Arrays.asList(
        "my", "her", "his", "our", "their", "a", "the", "this", "that", "time", "class",
        "grace", "billing", "trial", "wait", "waiting", "free", "lock", "rest", "cooling", "notice"
    ));

    private static String applySpokenCommands(String s) {
        s = s.replaceAll("(?i)\\b(?:new\\s+paragraph|naya\\s+paragraph)\\b", "\n\n");
        s = s.replaceAll("(?i)\\b(?:new\\s+line|next\\s+line|nai\\s+line|nayi\\s+line)\\b", "\n");
        s = s.replaceAll("(?i)\\b(?:question\\s+mark|prashna\\s+chinh)\\b", "?");
        s = s.replaceAll("(?i)\\b(?:exclamation\\s+(?:mark|point))\\b", "!");
        s = s.replaceAll("(?i)\\b(?:full\\s+stop|poorna\\s+viram|purna\\s+viram|dot\\s+period)\\b", ".");
        // Only treat trailing "period" as punctuation when not preceded by a noun modifier ("my period", "time period").
        Matcher pm = PAT_TRAILING_PERIOD.matcher(s);
        if (pm.matches()) {
            String prevBare = pm.group(2).toLowerCase(Locale.ROOT).replaceAll("[^a-z]", "");
            if (!PERIOD_NOUN_PREV.contains(prevBare)) {
                s = pm.group(1) + pm.group(2) + ".";
            }
        }
        s = s.replaceAll("(?i)\\bsemi[-\\s]?colon\\b", ";");
        s = s.replaceAll("(?i)\\bcolon\\b", ":");
        s = s.replaceAll("(?i)\\bcomma\\b", ",");
        return s;
    }

    private static String removeFillersAndStutters(String s) {
        // Explicit multi-word fillers surrounded by pause/start or paired with another filler
        s = s.replaceAll("(?i)\\b(?:um+|uh+|er+|ah+|hmm+|hm+|erm+)\\s+like\\b", " ");
        s = s.replaceAll("(?i)\\blike\\s+(?:um+|uh+|er+|ah+|hmm+|hm+|erm+)\\b", " ");
        s = s.replaceAll("(?i),\\s*like\\s*,", ",");
        s = s.replaceAll("(?i)\\b(?:um+|uh+|er+|ah+|hmm+|hm+|erm+)\\b", " ");
        // Remove standalone "you know" when clearly conversational filler (start or comma-adjacent)
        s = s.replaceAll("(?i)(?:^|,\\s*)you\\s+know\\s*,?\\s*", " ");
        s = s.replaceAll("(?i),\\s*you\\s+know\\s*(?=[.,!?;]|$)", "");
        // Remove filler "matlab" / "yaani" only at sentence start or comma-wrapped
        s = s.replaceAll("(?i)(?:^|(?<=[.!?\\n]\\s))(?:matlab|yaani)\\s*,?\\s*", "");
        s = s.replaceAll("(?i),\\s*(?:matlab|yaani)\\s*,", ",");

        // Collapse whitespace (preserving newlines)
        s = s.replaceAll("[ \\t]+", " ");

        // Remove consecutive duplicate stutters (keeping intentional Hindi reduplications)
        String[] lines = s.split("\n", -1);
        StringBuilder out = new StringBuilder(s.length());
        for (int li = 0; li < lines.length; li++) {
            if (li > 0) out.append('\n');
            String line = lines[li].trim();
            if (line.isEmpty()) continue;
            String[] toks = line.split(" ");
            String prevBare = null;
            for (String tok : toks) {
                String bare = tok.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9']", "");
                if (!bare.isEmpty() && bare.equals(prevBare) && !HINDI_REDUPS.contains(bare)) {
                    // Preserve any trailing punctuation from duplicate if previous had none
                    if (out.length() > 0 && isPunctEnd(tok.charAt(tok.length() - 1))
                            && !isPunctEnd(out.charAt(out.length() - 1))) {
                        out.append(tok.charAt(tok.length() - 1));
                    }
                    continue;
                }
                if (out.length() > 0 && out.charAt(out.length() - 1) != '\n') out.append(' ');
                out.append(tok);
                prevBare = bare.isEmpty() ? null : bare;
            }
        }
        return out.toString();
    }

    private static String applyBacktracks(String s) {
        // Loop up to 3 times for chained corrections ("5 actually 6 no wait 7 pm")
        for (int iter = 0; iter < 3; iter++) {
            Matcher m = BACKTRACK_RE.matcher(s);
            StringBuffer sb = new StringBuffer();
            boolean changed = false;
            while (m.find()) {
                String first = m.group(1);
                String second = m.group(2);
                if (isCompatibleBacktrack(first, second)) {
                    // If user said "5 actually 6 pm", carry "pm" onto replacement automatically (second already has it)
                    m.appendReplacement(sb, Matcher.quoteReplacement(second));
                    changed = true;
                } else {
                    m.appendReplacement(sb, Matcher.quoteReplacement(m.group(0)));
                }
            }
            m.appendTail(sb);
            s = sb.toString();
            if (!changed) break;
        }
        return s;
    }

    private static boolean isCompatibleBacktrack(String a, String b) {
        String al = a.toLowerCase(Locale.ROOT).trim();
        String bl = b.toLowerCase(Locale.ROOT).trim();
        if (al.isEmpty() || bl.isEmpty() || al.equals(bl)) return false;
        String af = al.split("\\s+")[0];
        String bf = bl.split("\\s+")[0];
        boolean aNum = af.matches("₹?\\d+(?::\\d{2})?(?:\\.\\d{1,2})?") || WORD_NUM.containsKey(af);
        boolean bNum = bf.matches("₹?\\d+(?::\\d{2})?(?:\\.\\d{1,2})?") || WORD_NUM.containsKey(bf);
        if (aNum && bNum) return true;
        if (DAYS.contains(af) && DAYS.contains(bf)) return true;
        // Same trailing unit (e.g., "red shirt" vs not matched; "5 baje" vs "6 baje" handled above)
        String[] ap = al.split("\\s+"), bp = bl.split("\\s+");
        if (ap.length == 2 && bp.length == 2 && ap[1].equals(bp[1])) return true;
        return false;
    }

    private static String normalizeNumbersAndCurrency(String s) {
        // Normalize "p m" / "p.m." / "a m" / "a.m."
        s = s.replaceAll("(?i)\\bp\\.?\\s*m\\.?(?=\\b|\\s|$|[.,!?])", "pm");
        s = s.replaceAll("(?i)\\ba\\.?\\s*m\\.?(?=\\b|\\s|$|[.,!?])", "am");

        // Spoken word numbers before time/currency/unit words
        Pattern numUnit = Pattern.compile(
            "(?i)\\b(zero|one|two|three|four|five|six|seven|eight|nine|ten|eleven|twelve|fifteen|twenty|thirty|forty|fifty|hundred)"
            + "\\s+(am|pm|baje|rupees|rupee|rupaye|rs|percent|minutes|mins|hours)\\b"
        );
        Matcher m = numUnit.matcher(s);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String d = WORD_NUM.get(m.group(1).toLowerCase(Locale.ROOT));
            String unit = m.group(2);
            m.appendReplacement(sb, Matcher.quoteReplacement((d != null ? d : m.group(1)) + " " + unit));
        }
        m.appendTail(sb);
        s = sb.toString();

        // INR currency normalization
        s = s.replaceAll("(?i)\\b(\\d+(?:,\\d{2,3})*(?:\\.\\d{1,2})?)\\s*(?:rupees|rupee|rupaye|rs\\.?|inr)\\b", "₹$1");
        s = s.replaceAll("(?i)\\b(?:rs\\.?|inr)\\s*(\\d+(?:,\\d{2,3})*(?:\\.\\d{1,2})?)\\b", "₹$1");

        // Percentage normalization
        s = s.replaceAll("(?i)\\b(\\d+(?:\\.\\d+)?)\\s+percent\\b", "$1%");
        return s;
    }

    private static String cleanPunctSpacing(String s) {
        s = s.replaceAll("[ \\t]+([.,!?;:])", "$1");
        s = s.replaceAll("([.,!?;:])(?=[A-Za-z0-9₹])", "$1 ");
        s = s.replaceAll("([.,!?]){2,}", "$1");
        s = s.replaceAll("[ \\t]+\\n", "\n");
        s = s.replaceAll("\\n[ \\t]+", "\n");
        s = s.replaceAll("\\n{3,}", "\n\n");
        s = s.replaceAll("[ \\t]{2,}", " ");
        // Drop orphan leading punctuation created by filler stripping
        s = s.replaceAll("^[,;:\\s]+", "");
        return s.trim();
    }

    private static String applyFormalExpansions(String s) {
        for (Map.Entry<String, String> e : FORMAL_EXPAND.entrySet()) {
            s = s.replaceAll("(?i)\\b" + Pattern.quote(e.getKey()) + "\\b", Matcher.quoteReplacement(e.getValue()));
        }
        return s;
    }

    private static String formatBullets(String s, boolean autoPunct) {
        // Split on newlines, sentence enders, or conversational list connectors
        String norm = s.replaceAll("(?i)\\s+(?:and\\s+then|also|aur\\s+phir)\\s+", "\n");
        String[] rawParts = norm.split("(?:\\n+|(?<=[.!?])\\s+)");
        StringBuilder out = new StringBuilder();
        for (String part : rawParts) {
            String item = part.trim().replaceAll("^[-•*\\s]+", "");
            if (item.isEmpty()) continue;
            if (autoPunct) {
                item = fixStandaloneI(item);
                item = Character.toUpperCase(item.charAt(0)) + item.substring(1);
            }
            if (out.length() > 0) out.append('\n');
            out.append("- ").append(item);
        }
        return out.toString();
    }

    private static String fixStandaloneI(String s) {
        s = s.replaceAll("(?i)\\bi\\b", "I");
        s = s.replaceAll("(?i)\\bi'(m|ll|ve|d)\\b", "I'$1");
        return s;
    }

    private static String capitalizeSentences(String s) {
        char[] arr = s.toCharArray();
        boolean capNext = true;
        for (int i = 0; i < arr.length; i++) {
            char c = arr[i];
            if (capNext && Character.isLetter(c)) {
                arr[i] = Character.toUpperCase(c);
                capNext = false;
            } else if (capNext && Character.isDigit(c)) {
                capNext = false;
            } else if (c == '.' || c == '!' || c == '?' || c == '\n') {
                capNext = true;
            }
        }
        return new String(arr);
    }

    private static String ensureTerminalPunct(String s, boolean casualChat) {
        String[] lines = s.split("\n", -1);
        StringBuilder out = new StringBuilder(s.length() + 4);
        for (int i = 0; i < lines.length; i++) {
            if (i > 0) out.append('\n');
            String line = lines[i].trim();
            if (line.isEmpty()) continue;
            char last = line.charAt(line.length() - 1);
            if (!isPunctEnd(last)) {
                if (looksLikeQuestion(line)) {
                    line += "?";
                } else if (!casualChat || line.split("\\s+").length > 12) {
                    line += ".";
                }
            }
            out.append(line);
        }
        return out.toString();
    }

    private static boolean looksLikeQuestion(String line) {
        String low = line.toLowerCase(Locale.ROOT).trim();
        if (low.isEmpty()) return false;
        String[] toks = low.split("\\s+");
        String first = toks[0].replaceAll("[^a-z']", "");
        if (EN_QUESTIONS.contains(first)) return true;
        for (String t : toks) {
            String bare = t.replaceAll("[^a-z']", "");
            if (HI_QUESTIONS.contains(bare)) return true;
        }
        if (low.endsWith(" right") || low.endsWith(" hai na") || low.endsWith(" haina")
                || low.endsWith(" na") || low.endsWith(" kya") || low.endsWith(" theek hai")) {
            return toks.length >= 2;
        }
        return false;
    }

    private static boolean isPunctEnd(char c) {
        return c == '.' || c == '!' || c == '?' || c == ',' || c == ';' || c == ':' || c == '।';
    }
}
