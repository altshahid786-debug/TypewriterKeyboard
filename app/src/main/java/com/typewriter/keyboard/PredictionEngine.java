package com.typewriter.keyboard;

import android.content.Context;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * High-accuracy word completion, keyboard-proximity Damerau-Levenshtein typo correction,
 * contraction fixer, personal user dictionary, and bigram next-word prediction engine.
 *
 * Loads 18 frequency-ranked, explicit-filtered offline dictionaries from assets/dict/<lang>.txt (449,146 words):
 *  - English: 80,000 clean words (FrequencyWords/OpenSubtitles 2018 CC BY-SA 4.0 + original Hinglish/contractions)
 *  - 17 other languages: up to 25,000 clean words each (mr/gu/pa from Wikimedia CC BY-SA 4.0 dumps)
 *  - Runtime explicit-word blocklist (explicit_block.txt) so suggestions/autocorrect/glide never emit profanity
 *
 * Zero network calls, instant prefix-bucketed lookup (<2ms), and zero tiny-word filler spam
 * when typing longer words.
 */
public class PredictionEngine {

    public static class Result {
        public final List<String> suggestions; // 3 chips: [left, center/primary, right] ("" if empty)
        public final int primaryIndex;         // index highlighted in toolbar (usually 1)
        public final String autoCorrectTarget; // non-null if pressing Space should auto-replace current word
        public final String[] tags;            // optional micro-annotations per chip ("AUTO", "Aa", "'", "ABBR", "MY", "")

        public Result(List<String> suggestions, int primaryIndex, String autoCorrectTarget) {
            this(suggestions, primaryIndex, autoCorrectTarget, new String[]{"", "", ""});
        }

        public Result(List<String> suggestions, int primaryIndex, String autoCorrectTarget, String[] tags) {
            this.suggestions = suggestions;
            this.primaryIndex = primaryIndex;
            this.autoCorrectTarget = autoCorrectTarget;
            this.tags = tags != null && tags.length == 3 ? tags : new String[]{"", "", ""};
        }
    }

    // Fast indexed dictionary per language
    public static class LangIndex {
        public final String lang;
        public final String[] words;
        public final String[] lowerWords;
        public final Map<String, Integer> rankMap;
        public final Map<Character, int[]> byFirst;
        public final Map<String, int[]> byPrefix2;

        LangIndex(String lang, List<String> wordList) {
            this.lang = lang;
            int n = wordList.size();
            this.words = new String[n];
            this.lowerWords = new String[n];
            this.rankMap = new HashMap<>(n * 2);
            Map<Character, List<Integer>> firstTmp = new HashMap<>();
            Map<String, List<Integer>> pref2Tmp = new HashMap<>();
            Locale loc = "en".equals(lang) ? Locale.US : Locale.ROOT;

            int idx = 0;
            for (String w : wordList) {
                String low = w.toLowerCase(loc);
                if (rankMap.containsKey(low) || low.isEmpty()) continue;
                words[idx] = w;
                lowerWords[idx] = low;
                rankMap.put(low, idx);
                char c0 = low.charAt(0);
                firstTmp.computeIfAbsent(c0, k -> new ArrayList<>()).add(idx);
                if (low.length() >= 2) {
                    String p2 = low.substring(0, 2);
                    pref2Tmp.computeIfAbsent(p2, k -> new ArrayList<>()).add(idx);
                }
                idx++;
            }
            this.byFirst = toArrayMap(firstTmp);
            this.byPrefix2 = toArrayMap(pref2Tmp);
        }

        private static <K> Map<K, int[]> toArrayMap(Map<K, List<Integer>> src) {
            Map<K, int[]> dst = new HashMap<>(src.size() * 2);
            for (Map.Entry<K, List<Integer>> e : src.entrySet()) {
                List<Integer> l = e.getValue();
                int[] arr = new int[l.size()];
                for (int i = 0; i < l.size(); i++) arr[i] = l.get(i);
                dst.put(e.getKey(), arr);
            }
            return dst;
        }
    }

    private static final Map<String, LangIndex> CACHE = new ConcurrentHashMap<>();
    private static final Map<String, LangIndex> FALLBACK_CACHE = new ConcurrentHashMap<>();
    private static final Map<String, Set<String>> USER_WORDS = new ConcurrentHashMap<>();
    private static final Map<String, Map<String, Integer>> PENDING_COUNTS = new ConcurrentHashMap<>();
    private static final Set<String> LOADING = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private static final ThreadLocal<float[][]> DP_BUF = ThreadLocal.withInitial(() -> new float[44][44]);
    private static final Set<String> EXPLICIT_SET = Collections.newSetFromMap(new ConcurrentHashMap<>());
    public static volatile boolean blockExplicit = true;
    private static volatile Context appCtx = null;

    public static boolean isExplicit(String word) {
        if (!blockExplicit || word == null || word.isEmpty()) return false;
        return EXPLICIT_SET.contains(word.toLowerCase(Locale.ROOT));
    }

    public static void injectExplicitForTest(Collection<String> words) {
        EXPLICIT_SET.clear();
        for (String w : words) {
            if (w != null && !w.trim().isEmpty()) EXPLICIT_SET.add(w.trim().toLowerCase(Locale.ROOT));
        }
    }

    // Minimal inline fallback before async asset load completes (or for pure JVM unit tests)
    private static final String[] FALLBACK_EN = {
        "the","be","to","of","and","a","in","that","have","I","it","for","not","on","with","he","as","you","do","at",
        "this","but","his","by","from","they","we","say","her","she","or","an","will","my","one","all","would","there",
        "their","what","so","up","out","if","about","who","get","which","go","me","when","make","can","like","time",
        "no","just","him","know","take","people","into","year","your","good","some","could","them","see","other","than",
        "then","now","look","only","come","its","over","think","also","back","after","use","two","how","our","work",
        "first","well","way","even","new","want","because","any","these","give","day","most","us","is","are","was",
        "were","been","has","had","did","does","done","doing","going","getting","making","looking","thinking","coming",
        "hello","hey","hi","morning","afternoon","evening","night","tonight","today","tomorrow","yesterday","weekend",
        "please","thank","thanks","sorry","welcome","awesome","great","amazing","wonderful","beautiful","beautifully",
        "pretty","cute","nice","cool","sweet","happy","excited","love","friend","friends","family","home","house",
        "work","school","office","meeting","message","call","phone","number","wait","waiting","ready","soon","later",
        "always","never","maybe","really","actually","probably","definitely","comfort","comfortable","uncomfortable",
        "understand","understanding","remember","forget","believe","receive","keyboard","typewriter","language","dictionary",
        "suggestion","suggestions","I'm","I've","I'll","I'd","don't","can't","won't","didn't","isn't","aren't","you're",
        "it's","that's","what's","there's","let's","walking","running","talking","writing","reading","playing"
    };
    private static final LangIndex FALLBACK_EN_INDEX = new LangIndex("en", Arrays.asList(FALLBACK_EN));

    // Direct autocorrect map for contractions, high-confidence misspellings & chat shorthand
    private static final Map<String, String> AUTOCORRECT = new HashMap<>();
    static {
        // Contractions (missing apostrophe + lowercase i' forms)
        AUTOCORRECT.put("im", "I'm");
        AUTOCORRECT.put("i'm", "I'm");
        AUTOCORRECT.put("i'll", "I'll");
        AUTOCORRECT.put("ive", "I've");
        AUTOCORRECT.put("i've", "I've");
        AUTOCORRECT.put("i'd", "I'd");
        AUTOCORRECT.put("dont", "don't");
        AUTOCORRECT.put("cant", "can't");
        AUTOCORRECT.put("wont", "won't");
        AUTOCORRECT.put("didnt", "didn't");
        AUTOCORRECT.put("isnt", "isn't");
        AUTOCORRECT.put("arent", "aren't");
        AUTOCORRECT.put("wasnt", "wasn't");
        AUTOCORRECT.put("werent", "weren't");
        AUTOCORRECT.put("hasnt", "hasn't");
        AUTOCORRECT.put("havent", "haven't");
        AUTOCORRECT.put("hadnt", "hadn't");
        AUTOCORRECT.put("doesnt", "doesn't");
        AUTOCORRECT.put("shouldnt", "shouldn't");
        AUTOCORRECT.put("wouldnt", "wouldn't");
        AUTOCORRECT.put("couldnt", "couldn't");
        AUTOCORRECT.put("mustnt", "mustn't");
        AUTOCORRECT.put("mightnt", "mightn't");
        AUTOCORRECT.put("neednt", "needn't");
        AUTOCORRECT.put("oughtnt", "oughtn't");
        AUTOCORRECT.put("darent", "daren't");
        AUTOCORRECT.put("aint", "ain't");
        AUTOCORRECT.put("shant", "shan't");
        AUTOCORRECT.put("youre", "you're");
        AUTOCORRECT.put("youve", "you've");
        AUTOCORRECT.put("youll", "you'll");
        AUTOCORRECT.put("youd", "you'd");
        AUTOCORRECT.put("theyre", "they're");
        AUTOCORRECT.put("theyve", "they've");
        AUTOCORRECT.put("theyll", "they'll");
        AUTOCORRECT.put("theyd", "they'd");
        AUTOCORRECT.put("itd", "it'd");
        AUTOCORRECT.put("hed", "he'd");
        AUTOCORRECT.put("thats", "that's");
        AUTOCORRECT.put("thatd", "that'd");
        AUTOCORRECT.put("thatve", "that've");
        AUTOCORRECT.put("whats", "what's");
        AUTOCORRECT.put("whatll", "what'll");
        AUTOCORRECT.put("whatre", "what're");
        AUTOCORRECT.put("whatve", "what've");
        AUTOCORRECT.put("whatd", "what'd");
        AUTOCORRECT.put("whos", "who's");
        AUTOCORRECT.put("wholl", "who'll");
        AUTOCORRECT.put("whove", "who've");
        AUTOCORRECT.put("theres", "there's");
        AUTOCORRECT.put("therell", "there'll");
        AUTOCORRECT.put("thered", "there'd");
        AUTOCORRECT.put("therere", "there're");
        AUTOCORRECT.put("heres", "here's");
        AUTOCORRECT.put("lets", "let's");
        AUTOCORRECT.put("wheres", "where's");
        AUTOCORRECT.put("wherell", "where'll");
        AUTOCORRECT.put("whered", "where'd");
        AUTOCORRECT.put("whens", "when's");
        AUTOCORRECT.put("whys", "why's");
        AUTOCORRECT.put("whyd", "why'd");
        AUTOCORRECT.put("hows", "how's");
        AUTOCORRECT.put("howd", "how'd");
        AUTOCORRECT.put("thisll", "this'll");
        AUTOCORRECT.put("shes", "she's");
        AUTOCORRECT.put("hes", "he's");
        AUTOCORRECT.put("i", "I");
        // Frequent typos & transpositions
        AUTOCORRECT.put("teh", "the");
        AUTOCORRECT.put("hte", "the");
        AUTOCORRECT.put("adn", "and");
        AUTOCORRECT.put("nad", "and");
        AUTOCORRECT.put("taht", "that");
        AUTOCORRECT.put("waht", "what");
        AUTOCORRECT.put("whta", "what");
        AUTOCORRECT.put("wiht", "with");
        AUTOCORRECT.put("whit", "with");
        AUTOCORRECT.put("yuo", "you");
        AUTOCORRECT.put("oyu", "you");
        AUTOCORRECT.put("yuor", "your");
        AUTOCORRECT.put("tihs", "this");
        AUTOCORRECT.put("thsi", "this");
        AUTOCORRECT.put("hvae", "have");
        AUTOCORRECT.put("ahve", "have");
        AUTOCORRECT.put("becuase", "because");
        AUTOCORRECT.put("beacuse", "because");
        AUTOCORRECT.put("becasue", "because");
        AUTOCORRECT.put("bcoz", "because");
        AUTOCORRECT.put("bcuz", "because");
        AUTOCORRECT.put("recieve", "receive");
        AUTOCORRECT.put("reccomend", "recommend");
        AUTOCORRECT.put("recomend", "recommend");
        AUTOCORRECT.put("beleive", "believe");
        AUTOCORRECT.put("acheive", "achieve");
        AUTOCORRECT.put("freind", "friend");
        AUTOCORRECT.put("frined", "friend");
        AUTOCORRECT.put("definately", "definitely");
        AUTOCORRECT.put("definatly", "definitely");
        AUTOCORRECT.put("definitly", "definitely");
        AUTOCORRECT.put("seperate", "separate");
        AUTOCORRECT.put("occured", "occurred");
        AUTOCORRECT.put("occurence", "occurrence");
        AUTOCORRECT.put("untill", "until");
        AUTOCORRECT.put("writting", "writing");
        AUTOCORRECT.put("tomorow", "tomorrow");
        AUTOCORRECT.put("tommorow", "tomorrow");
        AUTOCORRECT.put("tommorw", "tomorrow");
        AUTOCORRECT.put("tmrw", "tomorrow");
        AUTOCORRECT.put("yestarday", "yesterday");
        AUTOCORRECT.put("mornng", "morning");
        AUTOCORRECT.put("morining", "morning");
        AUTOCORRECT.put("beautifull", "beautiful");
        AUTOCORRECT.put("beutiful", "beautiful");
        AUTOCORRECT.put("langauge", "language");
        AUTOCORRECT.put("keybord", "keyboard");
        AUTOCORRECT.put("keybaord", "keyboard");
        AUTOCORRECT.put("typwriter", "typewriter");
        AUTOCORRECT.put("thnaks", "thanks");
        AUTOCORRECT.put("thanx", "thanks");
        AUTOCORRECT.put("thx", "thanks");
        AUTOCORRECT.put("pls", "please");
        AUTOCORRECT.put("plz", "please");
        AUTOCORRECT.put("plese", "please");
        AUTOCORRECT.put("sory", "sorry");
        AUTOCORRECT.put("srry", "sorry");
        AUTOCORRECT.put("hapy", "happy");
        AUTOCORRECT.put("helo", "hello");
        AUTOCORRECT.put("hllo", "hello");
        AUTOCORRECT.put("gud", "good");
        AUTOCORRECT.put("lvoe", "love");
        AUTOCORRECT.put("loev", "love");
        AUTOCORRECT.put("giong", "going");
        AUTOCORRECT.put("goign", "going");
        AUTOCORRECT.put("coimg", "coming");
        AUTOCORRECT.put("comign", "coming");
        AUTOCORRECT.put("realy", "really");
        AUTOCORRECT.put("awesom", "awesome");
        AUTOCORRECT.put("awsome", "awesome");
        AUTOCORRECT.put("greate", "great");
        AUTOCORRECT.put("wierd", "weird");
        AUTOCORRECT.put("alway", "always");
        AUTOCORRECT.put("alwyas", "always");
        AUTOCORRECT.put("alredy", "already");
        AUTOCORRECT.put("abotu", "about");
        AUTOCORRECT.put("jsut", "just");
        AUTOCORRECT.put("konw", "know");
        AUTOCORRECT.put("nkow", "know");
        AUTOCORRECT.put("liek", "like");
        AUTOCORRECT.put("mkae", "make");
        AUTOCORRECT.put("soem", "some");
        AUTOCORRECT.put("thign", "thing");
        AUTOCORRECT.put("thigns", "things");
        AUTOCORRECT.put("tiem", "time");
        AUTOCORRECT.put("todya", "today");
        AUTOCORRECT.put("verry", "very");
        AUTOCORRECT.put("vrey", "very");
        AUTOCORRECT.put("wher", "where");
        AUTOCORRECT.put("wich", "which");
        AUTOCORRECT.put("thier", "their");
        AUTOCORRECT.put("woudl", "would");
        AUTOCORRECT.put("coudl", "could");
        AUTOCORRECT.put("shoudl", "should");
        AUTOCORRECT.put("peopel", "people");
        AUTOCORRECT.put("poeple", "people");
        AUTOCORRECT.put("bday", "birthday");
        AUTOCORRECT.put("msg", "message");
        AUTOCORRECT.put("ur", "your");
        AUTOCORRECT.put("u", "you");
        AUTOCORRECT.put("r", "are");
        AUTOCORRECT.put("gr8", "great");
        AUTOCORRECT.put("l8r", "later");
        AUTOCORRECT.put("congrts", "congrats");
        AUTOCORRECT.put("appriciate", "appreciate");
        AUTOCORRECT.put("imediately", "immediately");
        AUTOCORRECT.put("intresting", "interesting");
        AUTOCORRECT.put("intersting", "interesting");
        AUTOCORRECT.put("diffrent", "different");
        AUTOCORRECT.put("importent", "important");
        AUTOCORRECT.put("availble", "available");
        AUTOCORRECT.put("necesary", "necessary");
        AUTOCORRECT.put("neccessary", "necessary");
        AUTOCORRECT.put("remmber", "remember");
        AUTOCORRECT.put("remeber", "remember");
        AUTOCORRECT.put("queston", "question");
        AUTOCORRECT.put("answr", "answer");
        AUTOCORRECT.put("problm", "problem");
        AUTOCORRECT.put("sucess", "success");
        AUTOCORRECT.put("succesful", "successful");
        AUTOCORRECT.put("suprise", "surprise");
        AUTOCORRECT.put("surprize", "surprise");
        AUTOCORRECT.put("famly", "family");
        AUTOCORRECT.put("phne", "phone");
        AUTOCORRECT.put("wether", "weather");
        AUTOCORRECT.put("calender", "calendar");
        AUTOCORRECT.put("goverment", "government");
        AUTOCORRECT.put("buisness", "business");
        AUTOCORRECT.put("adress", "address");
        AUTOCORRECT.put("accomodate", "accommodate");
        AUTOCORRECT.put("acomodate", "accommodate");
        AUTOCORRECT.put("embarass", "embarrass");
        AUTOCORRECT.put("embarasing", "embarrassing");
        AUTOCORRECT.put("completly", "completely");
        AUTOCORRECT.put("finaly", "finally");
        AUTOCORRECT.put("happend", "happened");
        AUTOCORRECT.put("knowlege", "knowledge");
        AUTOCORRECT.put("mesage", "message");
        AUTOCORRECT.put("opnion", "opinion");
        AUTOCORRECT.put("perfct", "perfect");
        AUTOCORRECT.put("posible", "possible");
        AUTOCORRECT.put("probaly", "probably");
        AUTOCORRECT.put("maintainance", "maintenance");
        AUTOCORRECT.put("priviledge", "privilege");
        AUTOCORRECT.put("responsibilty", "responsibility");
        AUTOCORRECT.put("guarentee", "guarantee");
        AUTOCORRECT.put("independant", "independent");
        AUTOCORRECT.put("mispelled", "misspelled");
        AUTOCORRECT.put("noticable", "noticeable");
        AUTOCORRECT.put("percieve", "perceive");
        AUTOCORRECT.put("posession", "possession");
        AUTOCORRECT.put("prefered", "preferred");
        AUTOCORRECT.put("refered", "referred");
        AUTOCORRECT.put("religous", "religious");
        AUTOCORRECT.put("rythm", "rhythm");
        AUTOCORRECT.put("scedule", "schedule");
        AUTOCORRECT.put("truely", "truly");
        AUTOCORRECT.put("usefull", "useful");
        AUTOCORRECT.put("vacum", "vacuum");
        AUTOCORRECT.put("somethng", "something");
        AUTOCORRECT.put("someting", "something");
        AUTOCORRECT.put("anythng", "anything");
        AUTOCORRECT.put("everythng", "everything");
        AUTOCORRECT.put("nothng", "nothing");
        AUTOCORRECT.put("understnd", "understand");
        AUTOCORRECT.put("tonite", "tonight");
        AUTOCORRECT.put("welcom", "welcome");
        AUTOCORRECT.put("gratefull", "grateful");
        AUTOCORRECT.put("foriegn", "foreign");
        AUTOCORRECT.put("commitee", "committee");
        AUTOCORRECT.put("unbeliveable", "unbelievable");
        AUTOCORRECT.put("helo", "hello");
        AUTOCORRECT.put("hllo", "hello");
        AUTOCORRECT.put("helllo", "hello");
        AUTOCORRECT.put("tomorow", "tomorrow");
        AUTOCORRECT.put("tommorow", "tomorrow");
        AUTOCORRECT.put("tommorrow", "tomorrow");
        AUTOCORRECT.put("hapy", "happy");
        AUTOCORRECT.put("beleive", "believe");
        AUTOCORRECT.put("recieve", "receive");
        AUTOCORRECT.put("begining", "beginning");
        AUTOCORRECT.put("writting", "writing");
        AUTOCORRECT.put("speling", "spelling");
        AUTOCORRECT.put("grammer", "grammar");
        AUTOCORRECT.put("untill", "until");
        AUTOCORRECT.put("seperate", "separate");
        AUTOCORRECT.put("definately", "definitely");
        AUTOCORRECT.put("definatly", "definitely");
        AUTOCORRECT.put("wich", "which");
        AUTOCORRECT.put("becuase", "because");
        AUTOCORRECT.put("becoz", "because");
        AUTOCORRECT.put("thier", "their");
        AUTOCORRECT.put("freind", "friend");
        AUTOCORRECT.put("frined", "friend");
        AUTOCORRECT.put("beautifull", "beautiful");
        AUTOCORRECT.put("beutiful", "beautiful");
        AUTOCORRECT.put("occured", "occurred");
        AUTOCORRECT.put("mornig", "morning");
        AUTOCORRECT.put("morining", "morning");
        AUTOCORRECT.put("thnaks", "thanks");
        AUTOCORRECT.put("thnks", "thanks");
        AUTOCORRECT.put("thanku", "thank you");
        AUTOCORRECT.put("phoen", "phone");
        AUTOCORRECT.put("tody", "today");
        AUTOCORRECT.put("evry", "every");
        AUTOCORRECT.put("alwys", "always");
        AUTOCORRECT.put("alredy", "already");
        AUTOCORRECT.put("togther", "together");
        AUTOCORRECT.put("anothr", "another");
        AUTOCORRECT.put("messege", "message");
        AUTOCORRECT.put("msgage", "message");
        AUTOCORRECT.put("pleae", "please");
        AUTOCORRECT.put("plesae", "please");
        AUTOCORRECT.put("sory", "sorry");
        AUTOCORRECT.put("srry", "sorry");
        AUTOCORRECT.put("wrking", "working");
        AUTOCORRECT.put("comng", "coming");
        AUTOCORRECT.put("goin", "going");
        AUTOCORRECT.put("whta", "what");
        AUTOCORRECT.put("waht", "what");
        AUTOCORRECT.put("wher", "where");
        AUTOCORRECT.put("wnat", "want");
        AUTOCORRECT.put("konw", "know");
        AUTOCORRECT.put("jsut", "just");
        AUTOCORRECT.put("liek", "like");
        AUTOCORRECT.put("yuo", "you");
        AUTOCORRECT.put("wiht", "with");
        AUTOCORRECT.put("ahve", "have");
        AUTOCORRECT.put("hte", "the");
        AUTOCORRECT.put("teh", "the");
        AUTOCORRECT.put("adn", "and");
        AUTOCORRECT.put("nad", "and");
        AUTOCORRECT.put("fo", "of");
        AUTOCORRECT.put("taht", "that");
        AUTOCORRECT.put("thsi", "this");
        AUTOCORRECT.put("fomr", "from");
        AUTOCORRECT.put("gud", "good");
        AUTOCORRECT.put("goood", "good");
        AUTOCORRECT.put("achaa", "accha");
        AUTOCORRECT.put("nahii", "nahi");
        AUTOCORRECT.put("nhi", "nahi");
        AUTOCORRECT.put("kyaa", "kya");
        AUTOCORRECT.put("bhut", "bahut");
        AUTOCORRECT.put("bht", "bahut");
        AUTOCORRECT.put("hnn", "haan");
        AUTOCORRECT.put("kyuki", "kyunki");
        AUTOCORRECT.put("mtlb", "matlab");
        AUTOCORRECT.put("thk", "theek");
        AUTOCORRECT.put("bhiaya", "bhaiya");
        AUTOCORRECT.put("shukrya", "shukriya");
        AUTOCORRECT.put("namste", "namaste");
        AUTOCORRECT.put("biryni", "biryani");
        AUTOCORRECT.put("watsp", "WhatsApp");
        AUTOCORRECT.put("whtsp", "WhatsApp");
        // v2.8.0 common grammar typos & clean Hinglish slang spelling fixes
        AUTOCORRECT.put("definetly", "definitely");
        AUTOCORRECT.put("alot", "a lot");
        AUTOCORRECT.put("thankyou", "thank you");
        AUTOCORRECT.put("noone", "no one");
        AUTOCORRECT.put("aswell", "as well");
        AUTOCORRECT.put("childs", "children");
        AUTOCORRECT.put("peoples", "people");
        AUTOCORRECT.put("informations", "information");
        AUTOCORRECT.put("advices", "advice");
        AUTOCORRECT.put("equipments", "equipment");
        AUTOCORRECT.put("furnitures", "furniture");
        AUTOCORRECT.put("feedbacks", "feedback");
        AUTOCORRECT.put("stuffs", "stuff");
        AUTOCORRECT.put("jugad", "jugaad");
        AUTOCORRECT.put("bindas", "bindaas");
        AUTOCORRECT.put("jhakas", "jhakaas");
        AUTOCORRECT.put("bawal", "bawaal");
        AUTOCORRECT.put("gajab", "gazab");
        // Proper nouns, days, months (excluding ambiguous "may"/"march"), brands, cities & festivals
        AUTOCORRECT.put("monday", "Monday");
        AUTOCORRECT.put("tuesday", "Tuesday");
        AUTOCORRECT.put("wednesday", "Wednesday");
        AUTOCORRECT.put("thursday", "Thursday");
        AUTOCORRECT.put("friday", "Friday");
        AUTOCORRECT.put("saturday", "Saturday");
        AUTOCORRECT.put("sunday", "Sunday");
        AUTOCORRECT.put("january", "January");
        AUTOCORRECT.put("february", "February");
        AUTOCORRECT.put("april", "April");
        AUTOCORRECT.put("june", "June");
        AUTOCORRECT.put("july", "July");
        AUTOCORRECT.put("august", "August");
        AUTOCORRECT.put("september", "September");
        AUTOCORRECT.put("october", "October");
        AUTOCORRECT.put("november", "November");
        AUTOCORRECT.put("december", "December");
        AUTOCORRECT.put("india", "India");
        AUTOCORRECT.put("indian", "Indian");
        AUTOCORRECT.put("delhi", "Delhi");
        AUTOCORRECT.put("mumbai", "Mumbai");
        AUTOCORRECT.put("bengaluru", "Bengaluru");
        AUTOCORRECT.put("bangalore", "Bangalore");
        AUTOCORRECT.put("hyderabad", "Hyderabad");
        AUTOCORRECT.put("chennai", "Chennai");
        AUTOCORRECT.put("kolkata", "Kolkata");
        AUTOCORRECT.put("pune", "Pune");
        AUTOCORRECT.put("whatsapp", "WhatsApp");
        AUTOCORRECT.put("youtube", "YouTube");
        AUTOCORRECT.put("google", "Google");
        AUTOCORRECT.put("android", "Android");
        AUTOCORRECT.put("iphone", "iPhone");
        AUTOCORRECT.put("instagram", "Instagram");
        AUTOCORRECT.put("diwali", "Diwali");
        AUTOCORRECT.put("holi", "Holi");
        AUTOCORRECT.put("eid", "Eid");
        AUTOCORRECT.put("christmas", "Christmas");
        AUTOCORRECT.put("english", "English");
        AUTOCORRECT.put("hindi", "Hindi");
        AUTOCORRECT.put("hinglish", "Hinglish");
        AUTOCORRECT.put("urdu", "Urdu");
        AUTOCORRECT.put("tamil", "Tamil");
        AUTOCORRECT.put("telugu", "Telugu");
        AUTOCORRECT.put("bengali", "Bengali");
        AUTOCORRECT.put("marathi", "Marathi");
        AUTOCORRECT.put("gujarati", "Gujarati");
        AUTOCORRECT.put("punjabi", "Punjabi");
        AUTOCORRECT.put("arabic", "Arabic");
        // Additional contractions, missing-apostrophe typos & punctuated abbreviations
        AUTOCORRECT.put("weve", "we've");
        AUTOCORRECT.put("itll", "it'll");
        AUTOCORRECT.put("thatll", "that'll");
        AUTOCORRECT.put("whod", "who'd");
        AUTOCORRECT.put("couldve", "could've");
        AUTOCORRECT.put("shouldve", "should've");
        AUTOCORRECT.put("wouldve", "would've");
        AUTOCORRECT.put("mustve", "must've");
        AUTOCORRECT.put("mightve", "might've");
        AUTOCORRECT.put("idve", "I'd've");
        AUTOCORRECT.put("youdve", "you'd've");
        AUTOCORRECT.put("wouldntve", "wouldn't've");
        AUTOCORRECT.put("couldntve", "couldn't've");
        AUTOCORRECT.put("shouldntve", "shouldn't've");
        AUTOCORRECT.put("yall", "y'all");
        AUTOCORRECT.put("yallve", "y'all've");
        AUTOCORRECT.put("maam", "ma'am");
        AUTOCORRECT.put("oclock", "o'clock");
        AUTOCORRECT.put("cmon", "c'mon");
        AUTOCORRECT.put("donts", "don'ts");
        AUTOCORRECT.put("someones", "someone's");
        AUTOCORRECT.put("everyones", "everyone's");
        AUTOCORRECT.put("anyones", "anyone's");
        AUTOCORRECT.put("nobodys", "nobody's");
        AUTOCORRECT.put("everybodys", "everybody's");
        AUTOCORRECT.put("somebodys", "somebody's");
        AUTOCORRECT.put("anybodys", "anybody's");
        AUTOCORRECT.put("everythings", "everything's");
        AUTOCORRECT.put("somethings", "something's");
        AUTOCORRECT.put("anythings", "anything's");
        AUTOCORRECT.put("nothings", "nothing's");
        AUTOCORRECT.put("iim", "I'm");
        AUTOCORRECT.put("dontt", "don't");
        AUTOCORRECT.put("cantt", "can't");
        AUTOCORRECT.put("wontt", "won't");
        AUTOCORRECT.put("didint", "didn't");
        AUTOCORRECT.put("doesint", "doesn't");
        AUTOCORRECT.put("dosent", "doesn't");
        AUTOCORRECT.put("wasint", "wasn't");
        AUTOCORRECT.put("isint", "isn't");
        AUTOCORRECT.put("arnt", "aren't");
        AUTOCORRECT.put("havnt", "haven't");
        AUTOCORRECT.put("shouldint", "shouldn't");
        AUTOCORRECT.put("wouldint", "wouldn't");
        AUTOCORRECT.put("couldint", "couldn't");
        AUTOCORRECT.put("shoudnt", "shouldn't");
        AUTOCORRECT.put("woudnt", "wouldn't");
        AUTOCORRECT.put("coudnt", "couldn't");
        AUTOCORRECT.put("shudnt", "shouldn't");
        AUTOCORRECT.put("wudnt", "wouldn't");
        AUTOCORRECT.put("cudnt", "couldn't");
        AUTOCORRECT.put("yuore", "you're");
        AUTOCORRECT.put("youer", "you're");
        AUTOCORRECT.put("tehyre", "they're");
        AUTOCORRECT.put("mr", "Mr.");
        AUTOCORRECT.put("mrs", "Mrs.");
        AUTOCORRECT.put("dr", "Dr.");
        AUTOCORRECT.put("prof", "Prof.");
        AUTOCORRECT.put("jr", "Jr.");
        AUTOCORRECT.put("sr", "Sr.");
        AUTOCORRECT.put("etc", "etc.");
        AUTOCORRECT.put("eg", "e.g.");
        AUTOCORRECT.put("ie", "i.e.");
        AUTOCORRECT.put("vs", "vs.");
        AUTOCORRECT.put("approx", "approx.");
        AUTOCORRECT.put("dept", "dept.");
        AUTOCORRECT.put("govt", "govt.");
        AUTOCORRECT.put("pvt", "Pvt.");
        AUTOCORRECT.put("ltd", "Ltd.");
        AUTOCORRECT.put("inc", "Inc.");
        AUTOCORRECT.put("esp", "esp.");
        AUTOCORRECT.put("blvd", "Blvd.");
    }

    // Ambiguous English words that gain apostrophes depending on context (always offered as chips + smart auto-fix)
    private static final Map<String, String> AMBIGUOUS_CONTRACTIONS = new HashMap<>();
    private static final Set<String> ILL_ADJ_PREV = new HashSet<>(Arrays.asList(
        "am","is","are","was","were","be","been","being","feel","feels","feeling","felt","look","looks","looking",
        "looked","seem","seems","seemed","get","getting","got","fall","fell","become","became","very","so","too",
        "quite","really","pretty","extremely","severely","gravely","terminally","mentally","physically","chronically",
        "critically","seriously","dangerously","suddenly","slightly","mildly","remain","remained","stay","stayed",
        "grow","grew","sound","sounds","sounded","an","the","my","your","his","her","their","our","this","that",
        "not","never","less","more","somewhat","rather","taken","struck","treated","speak","spoke","still"
    ));
    private static final Set<String> ILL_NOUN_NEXT = new HashSet<>(Arrays.asList(
        "effects","effect","health","will","fated","advised","mannered","tempered","gotten","equipped","prepared",
        "suited","timed","defined","treated","conceived","informed","considered"
    ));
    private static final Set<String> WERE_PLURAL_PREV = new HashSet<>(Arrays.asList(
        "they","you","we","there","who","people","friends","kids","boys","girls","men","women","things","cars",
        "days","others","some","many","most","few","both","all","those","these","what","where","when","how","why",
        "which","none","guys","folks","parents","brothers","sisters","teachers","students","workers","users",
        "customers","clients","members","players","teams","dogs","cats","houses","rooms","eyes","hands","words",
        "numbers","prices","times","years","months","weeks","hours","minutes","seconds","results","issues",
        "problems","questions","answers","messages","photos","videos","files","apps","phones"
    ));
    private static final Set<String> WERE_CONTRACTION_NEXT = new HashSet<>(Arrays.asList(
        "going","gonna","not","here","ready","sorry","happy","excited","glad","waiting","leaving","trying",
        "working","looking","talking","getting","doing","having","coming","making","meeting","starting","finishing",
        "planning","hoping","thinking","taking","moving","eating","staying","running","playing","watching","checking",
        "sending","calling","building","fixing","figuring","just","still","also","all","both","so","very","really",
        "too","pretty","quite","late","early","back","home","done","good","fine","ok","okay","sure","almost","about",
        "literally","actually","currently","finally","already","totally","definitely","probably","completely","open",
        "closed","free","busy","stuck","lost","right","wrong","safe","proud","grateful","blessed","lucky","awake",
        "asleep","out","off","on","in","at","up","down","over","under","together","alone","married","engaged","tired",
        "hungry","thirsty","sick","scared","worried","nervous","confused","amazed","shocked","surprised","annoyed",
        "bored","cool","set","sorted","supposed","using","buying","selling","reading","writing","driving","walking",
        "flying","headed","heading","reaching","arriving","bringing","ordering","booking","paying","asking","telling",
        "seeing","hearing","feeling","keeping","giving","helping","showing","winning","losing","saving","spending",
        "sharing","learning","teaching","studying","missing","loving","hating","needing","wanting","expecting",
        "celebrating","enjoying","living","sitting","standing","sleeping","waking","cooking","cleaning"
    ));
    private static final Set<String> NON_VERB_ING = new HashSet<>(Arrays.asList(
        "thing","ring","king","wing","sing","bring","spring","string","morning","evening","building","wedding",
        "nothing","something","anything","everything","ceiling","feeling","meaning","rating","setting","listing"
    ));
    private static final Set<String> WELL_ADVERB_PREV = new HashSet<>(Arrays.asList(
        "very","as","pretty","so","too","doing","going","went","work","works","worked","feel","feeling","felt",
        "know","knew","sleep","slept","eat","ate","play","played","get","done","oh","not","quite","really","fairly",
        "rather","this","that","it","is","was","are","were","be","looks","look","sounds","sound","reads","read",
        "writes","write","fits","fit","lives","lived","treated","handled","said","put","written","made","built",
        "designed","organized","paid","fed","known","received","deserved","earned","kept","dressed","behaved",
        "prepared","rested","ran","spoke","sung","thought","planned","balanced","connected","educated","formatted",
        "informed","lit","placed","respected","suited","timed","trained","understood","used"
    ));
    private static final Set<String> WELL_VERB_NEXT = new HashSet<>(Arrays.asList(
        "be","see","go","do","get","have","make","take","send","call","meet","try","check","come","start","stop",
        "finish","leave","talk","figure","find","keep","let","need","plan","bring","buy","pay","fix","help","give",
        "ask","tell","text","email","message","handle","manage","wait","stay","work","play","watch","show","put",
        "use","move","run","walk","drive","fly","eat","drink","sleep","catch","hit","know","learn","win","lose",
        "build","create","share","join","visit","cook","clean","order","book","grab","pick","sort","update","ship",
        "deliver","reply","respond","confirm","decide","discuss","review","write","read","reach","arrive","land",
        "return","head","pass","fail","save","spend","sell","add","remove","delete","change","open","close","lock",
        "unlock","set","test","verify","post","upload","download","install","restart","probably","definitely","also",
        "just","still","soon","never","always","gladly","happily","easily","quickly","totally","eventually",
        "certainly","surely","likely"
    ));
    private static final Set<String> ID_NOUN_PREV = new HashSet<>(Arrays.asList(
        "user","email","voter","photo","valid","my","your","his","her","their","our","the","an","a","apple",
        "google","face","touch","order","transaction","account","login","student","employee","tax","caller","track",
        "tracking","device","app","client","patient","member","ticket","case","booking","payment","session","job",
        "group","chat","room","team","channel","video","national","government","govt","aadhaar","aadhar","pan","no",
        "number","card","copy","proof","new","old","fake","real","wrong","same","unique","numeric","this","that",
        "what","with","without","by","on","from","for","of","in","give","send","show","need","enter","share","type",
        "paste","check","verify","upload","scan","forgot","reset","get","find","have","its","school","college",
        "office","work","bank","upi","gst","insta","instagram","twitter","discord","steam","game","player","wifi",
        "sim","passport","license","id"
    ));
    private static final Set<String> MODAL_D_NEXT = new HashSet<>(Arrays.asList(
        "love","like","prefer","rather","better","be","have","do","go","say","make","take","give","tell","ask",
        "get","want","need","hate","never","always","probably","definitely","totally","gladly","happily","really",
        "just","appreciate","suggest","recommend","buy","pay","try","call","send","check","wait","stay","leave",
        "come","meet","see","help","keep","pick","choose","assume","guess","think","expect","imagine","forget",
        "remember","miss","swap","skip","pass","agree","disagree","swear","bet"
    ));
    private static final Set<String> ITS_CONTRACTION_NEXT = new HashSet<>(Arrays.asList(
        "a","an","not","so","very","too","really","pretty","quite","just","okay","ok","fine","good","great","nice",
        "cool","bad","hard","easy","fun","sad","weird","crazy","amazing","awesome","beautiful","true","false","clear",
        "simple","possible","impossible","important","normal","ready","done","over","late","early","here","there",
        "up","down","out","off","back","gone","been","going","gonna","getting","working","happening","raining",
        "snowing","sunny","cold","hot","warm","dark","bright","worth","almost","already","always","never","still",
        "also","only","probably","definitely","actually","literally","completely","totally","better","worse","easier",
        "harder","cheaper","safer","faster","slower","bigger","smaller","closer","more","less","such","because",
        "called","named","meant","supposed","trying","me","you","us","him","her","them","alright","funny","scary",
        "boring","exciting","frustrating","annoying","stressful","helpful","useful","confusing","interesting",
        "surprising","obvious","safe","fair","time","about","no","all","my","your","our","his","their","like"
    ));
    private static final Set<String> ITS_TIME_BAD_PREV = new HashSet<>(Arrays.asList("in","during","of","from","at","before","after"));
    private static final Set<String> HELL_BAD_PREV = new HashSet<>(Arrays.asList(
        "the","in","to","of","from","what","like","go","living","literal","through","oh","bloody","damn",
        "freaking","pure","total","utter","absolute","sheer","freezing","cold","hot","raising","give","raised","all","no","for"
    ));
    private static final Set<String> SHELL_BAD_PREV = new HashSet<>(Arrays.asList(
        "a","an","the","sea","egg","turtle","hard","soft","outer","inner","snail","clam","crab","bomb","taco",
        "pasta","bash","linux","command","unix","power","reverse","secure","ssh","interactive","login","empty",
        "broken","cracked","protective","thin","thick","my","your","its","their","this","that"
    ));
    private static final Set<String> SHED_BAD_PREV = new HashSet<>(Arrays.asList(
        "a","an","the","to","wood","wooden","garden","tool","storage","bike","old","new","tiny","small","big",
        "backyard","tear","tears","blood","light","weight","skin","fur","hair","leaves","water","my","your","his",
        "her","our","their","this","that","have","has","had","did","not","never","just","also","already","would",
        "will","could","should","can","may","might","must"
    ));
    private static final Set<String> WED_BAD_PREV = new HashSet<>(Arrays.asList(
        "to","get","got","getting","newly","just","recently","happily","soon","secretly","will","would","they",
        "she","he","be","are","were","been","being","never","always","ever"
    ));
    private static final Set<String> THIRD_PERSON_VERB_NEXT = new HashSet<>(Arrays.asList(
        "be","go","do","get","have","make","take","see","say","come","call","send","tell","ask","give","help","try",
        "find","keep","leave","meet","need","want","know","love","hate","never","always","probably","definitely",
        "also","just","still","soon","not"
    ));
    static {
        AMBIGUOUS_CONTRACTIONS.put("ill", "I'll");
        AMBIGUOUS_CONTRACTIONS.put("were", "we're");
        AMBIGUOUS_CONTRACTIONS.put("well", "we'll");
        AMBIGUOUS_CONTRACTIONS.put("id", "I'd");
        AMBIGUOUS_CONTRACTIONS.put("its", "it's");
        AMBIGUOUS_CONTRACTIONS.put("hell", "he'll");
        AMBIGUOUS_CONTRACTIONS.put("shell", "she'll");
        AMBIGUOUS_CONTRACTIONS.put("shed", "she'd");
        AMBIGUOUS_CONTRACTIONS.put("wed", "we'd");
    }

    // Expanded natural English bigram next-word predictions (used ONLY after whitespace!)
    private static final Map<String, List<String>> NEXT = new HashMap<>();
    static {
        NEXT.put("i'm", Arrays.asList("going", "good", "sorry"));
        NEXT.put("i", Arrays.asList("am", "have", "will"));
        NEXT.put("the", Arrays.asList("best", "same", "next"));
        NEXT.put("a", Arrays.asList("lot", "good", "little"));
        NEXT.put("to", Arrays.asList("be", "do", "you"));
        NEXT.put("thank", Arrays.asList("you", "god", "you!"));
        NEXT.put("thanks", Arrays.asList("so much", "a lot", "for"));
        NEXT.put("how", Arrays.asList("are", "is", "about"));
        NEXT.put("are", Arrays.asList("you", "we", "they"));
        NEXT.put("what", Arrays.asList("is", "are", "about"));
        NEXT.put("where", Arrays.asList("are", "is", "did"));
        NEXT.put("when", Arrays.asList("are", "is", "will"));
        NEXT.put("why", Arrays.asList("are", "did", "not"));
        NEXT.put("who", Arrays.asList("is", "are", "was"));
        NEXT.put("good", Arrays.asList("morning", "night", "idea"));
        NEXT.put("happy", Arrays.asList("birthday", "to", "new"));
        NEXT.put("see", Arrays.asList("you", "soon", "ya"));
        NEXT.put("on", Arrays.asList("my", "the", "time"));
        NEXT.put("my", Arrays.asList("way", "friend", "phone"));
        NEXT.put("your", Arrays.asList("day", "name", "phone"));
        NEXT.put("our", Arrays.asList("team", "plan", "meeting"));
        NEXT.put("their", Arrays.asList("own", "home", "number"));
        NEXT.put("in", Arrays.asList("the", "my", "a"));
        NEXT.put("for", Arrays.asList("you", "the", "me"));
        NEXT.put("with", Arrays.asList("you", "me", "the"));
        NEXT.put("from", Arrays.asList("the", "my", "here"));
        NEXT.put("about", Arrays.asList("it", "the", "that"));
        NEXT.put("love", Arrays.asList("you", "this", "it"));
        NEXT.put("miss", Arrays.asList("you", "it", "everyone"));
        NEXT.put("hope", Arrays.asList("you", "it", "everything"));
        NEXT.put("wish", Arrays.asList("you", "all", "me"));
        NEXT.put("hello", Arrays.asList("everyone", "there", "how"));
        NEXT.put("hey", Arrays.asList("how", "there", "what's"));
        NEXT.put("have", Arrays.asList("a", "to", "you"));
        NEXT.put("don't", Arrays.asList("know", "worry", "think"));
        NEXT.put("can't", Arrays.asList("wait", "believe", "do"));
        NEXT.put("won't", Arrays.asList("be", "take", "work"));
        NEXT.put("can", Arrays.asList("you", "we", "i"));
        NEXT.put("could", Arrays.asList("you", "be", "we"));
        NEXT.put("should", Arrays.asList("we", "i", "be"));
        NEXT.put("would", Arrays.asList("you", "like", "be"));
        NEXT.put("will", Arrays.asList("be", "you", "send"));
        NEXT.put("want", Arrays.asList("to", "you", "some"));
        NEXT.put("need", Arrays.asList("to", "help", "some"));
        NEXT.put("going", Arrays.asList("to", "home", "out"));
        NEXT.put("come", Arrays.asList("on", "over", "here"));
        NEXT.put("call", Arrays.asList("me", "you", "later"));
        NEXT.put("send", Arrays.asList("me", "it", "the"));
        NEXT.put("check", Arrays.asList("it", "this", "your"));
        NEXT.put("tell", Arrays.asList("me", "him", "her"));
        NEXT.put("give", Arrays.asList("me", "it", "you"));
        NEXT.put("make", Arrays.asList("sure", "it", "a"));
        NEXT.put("take", Arrays.asList("care", "it", "a"));
        NEXT.put("get", Arrays.asList("it", "back", "ready"));
        NEXT.put("let's", Arrays.asList("go", "meet", "do"));
        NEXT.put("it's", Arrays.asList("a", "so", "okay"));
        NEXT.put("that's", Arrays.asList("great", "good", "true"));
        NEXT.put("what's", Arrays.asList("up", "going", "the"));
        NEXT.put("just", Arrays.asList("got", "wanted", "checked"));
        NEXT.put("really", Arrays.asList("good", "appreciate", "like"));
        NEXT.put("very", Arrays.asList("good", "nice", "happy"));
        NEXT.put("nice", Arrays.asList("to", "day", "one"));
        NEXT.put("sorry", Arrays.asList("for", "about", "i"));
        NEXT.put("please", Arrays.asList("send", "check", "let"));
        NEXT.put("looking", Arrays.asList("forward", "for", "at"));
        NEXT.put("waiting", Arrays.asList("for", "here", "to"));
        NEXT.put("talk", Arrays.asList("to", "soon", "later"));
        NEXT.put("feel", Arrays.asList("like", "good", "better"));
        NEXT.put("think", Arrays.asList("so", "about", "it's"));
        NEXT.put("know", Arrays.asList("what", "if", "that"));
        NEXT.put("yes", Arrays.asList("please", "sure", "it"));
        NEXT.put("no", Arrays.asList("problem", "worries", "thanks"));
        NEXT.put("ok", Arrays.asList("sure", "sounds", "got"));
    }

    // QWERTY key coordinates for keyboard-proximity typo weighting
    private static final float[][] KEY_POS = new float[26][2];
    static {
        String[] rows = {"qwertyuiop", "asdfghjkl", "zxcvbnm"};
        float[] offsets = {0f, 0.35f, 0.85f};
        for (int r = 0; r < rows.length; r++) {
            for (int c = 0; c < rows[r].length(); c++) {
                int idx = rows[r].charAt(c) - 'a';
                KEY_POS[idx][0] = r;
                KEY_POS[idx][1] = c + offsets[r];
            }
        }
    }

    private static float keySubCost(char a, char b) {
        if (a == b) return 0f;
        if (a >= 'a' && a <= 'z' && b >= 'a' && b <= 'z') {
            float dr = KEY_POS[a - 'a'][0] - KEY_POS[b - 'a'][0];
            float dc = KEY_POS[a - 'a'][1] - KEY_POS[b - 'a'][1];
            float d2 = dr * dr + dc * dc;
            if (d2 <= 1.65f) return 0.55f; // direct adjacent key!
            if (d2 <= 4.3f) return 0.85f;  // nearby key
            return 1.20f;                  // distant key
        }
        return 1.0f;
    }

    private static final char[][] ADJ_KEYS = new char[26][];
    static {
        for (int i = 0; i < 26; i++) {
            StringBuilder sb = new StringBuilder(8);
            float r0 = KEY_POS[i][0], c0 = KEY_POS[i][1];
            for (int j = 0; j < 26; j++) {
                if (i == j) continue;
                float dr = KEY_POS[j][0] - r0;
                float dc = KEY_POS[j][1] - c0;
                if (dr * dr + dc * dc <= 1.65f) sb.append((char) ('a' + j));
            }
            ADJ_KEYS[i] = sb.toString().toCharArray();
        }
    }
    private static final char[] EMPTY_CHARS = new char[0];

    private static char[] adjacentKeys(char ch) {
        if (ch < 'a' || ch > 'z') return EMPTY_CHARS;
        return ADJ_KEYS[ch - 'a'];
    }

    private static volatile boolean explicitLoaded = false;

    public static void init(Context ctx, Prefs prefs) {
        appCtx = ctx.getApplicationContext();
        String active = prefs != null ? prefs.getActiveLang() : "en";
        if (prefs != null) {
            blockExplicit = prefs.isBlockExplicitEnabled();
            USER_WORDS.put("en", Collections.synchronizedSet(new HashSet<>(lowerAll(prefs.getUserWords("en")))));
            if (!"en".equals(active)) {
                USER_WORDS.put(active, Collections.synchronizedSet(new HashSet<>(lowerAll(prefs.getUserWords(active)))));
            }
        }
        loadExplicitAsync();
        loadLangAsync("en");
        if (!"en".equals(active)) loadLangAsync(active);
    }

    private static void loadExplicitAsync() {
        if (explicitLoaded || appCtx == null) return;
        explicitLoaded = true;
        new Thread(() -> {
            try (InputStream is = appCtx.getAssets().open("dict/explicit_block.txt");
                 BufferedReader br = new BufferedReader(new InputStreamReader(is, "UTF-8"))) {
                String line;
                while ((line = br.readLine()) != null) {
                    String w = line.trim().toLowerCase(Locale.ROOT);
                    if (!w.isEmpty()) EXPLICIT_SET.add(w);
                }
            } catch (Exception ignored) {}
        }, "dict-explicit").start();
    }

    public static void loadLangAsync(String langCode) {
        final String code = (langCode == null || langCode.isEmpty()) ? "en" : langCode;
        if (CACHE.containsKey(code) || appCtx == null) return;
        if (!LOADING.add(code)) return;
        new Thread(() -> {
            try {
                LangIndex idx = loadFromAssets(appCtx, code);
                if (idx != null) CACHE.put(code, idx);
            } finally {
                LOADING.remove(code);
            }
        }, "dict-load-" + code).start();
    }

    // Allows pure-JVM tests to inject preloaded word lists directly
    public static void injectForTest(String lang, List<String> words) {
        CACHE.put(lang, new LangIndex(lang, words));
    }

    private static LangIndex loadFromAssets(Context ctx, String code) {
        List<String> list = new ArrayList<>(code.equals("en") ? 84000 : 26000);
        try (InputStream is = ctx.getAssets().open("dict/" + code + ".txt");
             BufferedReader br = new BufferedReader(new InputStreamReader(is, "UTF-8"))) {
            String line;
            while ((line = br.readLine()) != null) {
                String w = line.trim();
                if (!w.isEmpty()) list.add(w);
            }
            if (!list.isEmpty()) return new LangIndex(code, list);
        } catch (Exception ignored) {}
        return null;
    }

    private static Set<String> lowerAll(List<String> list) {
        Set<String> s = new HashSet<>();
        for (String w : list) s.add(w.toLowerCase(Locale.ROOT));
        return s;
    }

    /** Learn a word when user explicitly keeps it (left chip) or types it cleanly twice. */
    public static void learnWordExplicit(Prefs prefs, String lang, String word) {
        String code = (lang == null || lang.isEmpty()) ? "en" : lang;
        if (word == null || word.trim().length() < 2) return;
        String clean = word.trim();
        String low = clean.toLowerCase(Locale.ROOT);
        if (isExplicit(low)) return;
        USER_WORDS.computeIfAbsent(code, k -> Collections.synchronizedSet(new HashSet<>())).add(low);
        if (prefs != null) prefs.addUserWord(code, clean);
    }

    /** Remove a single word from personal dictionary and in-memory prediction cache. */
    public static void removeUserWord(Prefs prefs, String lang, String word) {
        String code = (lang == null || lang.isEmpty()) ? "en" : lang;
        if (word == null || word.trim().isEmpty()) return;
        String low = word.trim().toLowerCase(Locale.ROOT);
        Set<String> set = USER_WORDS.get(code);
        if (set != null) set.remove(low);
        Map<String, Integer> pending = PENDING_COUNTS.get(code);
        if (pending != null) pending.remove(low);
        if (prefs != null) prefs.removeUserWord(code, word);
    }

    /** Reload personal dictionary words for a language after backup restore. */
    public static void refreshUserWords(Prefs prefs, String lang) {
        if (prefs == null) return;
        String code = (lang == null || lang.isEmpty()) ? "en" : lang;
        USER_WORDS.put(code, Collections.synchronizedSet(new HashSet<>(lowerAll(prefs.getUserWords(code)))));
    }

    public static void noteTypedWord(Prefs prefs, String lang, String word) {
        String code = (lang == null || lang.isEmpty()) ? "en" : lang;
        if (word == null || word.length() < 3 || word.length() > 28) return;
        String low = word.toLowerCase(Locale.ROOT);
        if (isExplicit(low)) return;
        LangIndex idx = CACHE.get(code);
        if (idx != null && idx.rankMap.containsKey(low)) return; // already in dictionary
        Map<String, Integer> pending = PENDING_COUNTS.computeIfAbsent(code, k -> new ConcurrentHashMap<>());
        int c = pending.getOrDefault(low, 0) + 1;
        pending.put(low, c);
        if (c >= 2) {
            learnWordExplicit(prefs, code, word);
        }
    }

    public static void clearUserWords(Prefs prefs) {
        USER_WORDS.clear();
        PENDING_COUNTS.clear();
        if (prefs != null) prefs.clearUserWords();
    }

    /**
     * Returns normalized [0..1] probability weight for each next letter 'a'..'z'
     * given the current word prefix. Used by TypewriterKeyView Smart Tap Correction
     * to softly bias ambiguous edge taps between neighboring keys.
     */
    public static float[] likelyNextLetters(String langCode, String prefix) {
        if (prefix == null || prefix.isEmpty()) return null;
        String code = (langCode == null || langCode.isEmpty()) ? "en" : langCode;
        if (!isLatinScript(code)) return null;
        LangIndex index = CACHE.get(code);
        if (index == null) index = "en".equals(code) ? FALLBACK_EN_INDEX : null;
        if (index == null) return null;

        String low = prefix.toLowerCase(Locale.US);
        int L = low.length();
        char c0 = low.charAt(0);
        if (c0 < 'a' || c0 > 'z') return null;
        int[] bucket = L >= 2 ? index.byPrefix2.get(low.substring(0, 2)) : index.byFirst.get(c0);
        if (bucket == null) return null;

        float[] scores = new float[26];
        float max = 0f;
        int scanned = 0;
        for (int i : bucket) {
            if (++scanned > 260) break;
            String wl = index.lowerWords[i];
            if (wl.length() <= L || !wl.startsWith(low)) continue;
            if (isExplicit(wl)) continue;
            char nc = wl.charAt(L);
            if (nc >= 'a' && nc <= 'z') {
                float w = (float) (1.0 / (1.0 + Math.log1p(i)));
                scores[nc - 'a'] += w;
                if (scores[nc - 'a'] > max) max = scores[nc - 'a'];
            }
        }
        if (max <= 0f) return null;
        for (int k = 0; k < 26; k++) scores[k] /= max;
        return scores;
    }

    /**
     * O(1) synchronous check for Space autocorrect (contractions / high-confidence typos)
     * so rapid Space taps never miss fixes or apply a stale background suggestion.
     */
    public static String quickAutoCorrect(String langCode, String cleanToken) {
        return quickAutoCorrect(langCode, "", cleanToken, false);
    }

    /**
     * Context-aware O(1) synchronous check for Space/Enter/punctuation auto-correct
     * (contractions, lowercase i' forms, dotted abbreviations, and "ill" -> "I'll").
     */
    public static String quickAutoCorrect(String langCode, String prevWord, String cleanToken, boolean isSentenceStart) {
        if (cleanToken == null || cleanToken.isEmpty()) return null;
        String code = (langCode == null || langCode.isEmpty()) ? "en" : langCode;
        Locale loc = "en".equals(code) ? Locale.US : Locale.ROOT;
        String low = cleanToken.toLowerCase(loc);
        String prevLow = prevWord == null ? "" : prevWord.toLowerCase(loc).replaceAll("^[^a-z0-9']+|[^a-z0-9']+$", "");
        boolean firstCap = Character.isUpperCase(cleanToken.charAt(0));
        boolean allCaps = cleanToken.length() > 1 && cleanToken.equals(cleanToken.toUpperCase(loc));

        Set<String> uw = USER_WORDS.get(code);
        if (uw != null && uw.contains(low) && !"i".equals(low)) return null;
        if ("en".equals(code) && SLANG_WORDS.contains(low)) return null;

        if ("en".equals(code)) {
            if ("ill".equals(low) && !allCaps) {
                if (isSentenceStart || prevLow.isEmpty() || !ILL_ADJ_PREV.contains(prevLow)) {
                    return "I'll";
                }
                return null;
            }
            if ("ms".equals(low) && !allCaps) {
                if (!prevLow.isEmpty() && Character.isDigit(prevLow.charAt(prevLow.length() - 1))) {
                    return null;
                }
                return "Ms.";
            }
        }

        String fix = "en".equals(code) ? AUTOCORRECT.get(low)
            : (MultiLangPredictions.FIXES.get(code) != null ? MultiLangPredictions.FIXES.get(code).get(low) : null);
        if (fix == null || isExplicit(fix)) return null;
        String out = matchCase(fix, firstCap, allCaps, cleanToken, code);
        return out.equals(cleanToken) ? null : out;
    }

    public static final Set<String> SLANG_WORDS = new HashSet<>(Arrays.asList(
        "lowkey","highkey","fr","ngl","tbh","idk","imo","imho","fyi","brb","gtg","omw","rn","nvm","smh","wfh","wya",
        "lmk","hmu","iykyk","bet","sus","ghosted","slay","rizz","cooked","vibe","vibes","chill","chillax","lit","goat",
        "fomo","pov","btw","yaar","bhai","jugaad","bindaas","mast","jhakaas","bawaal","gazab","khatarnak","fodu",
        "timepass","bakwas","funda","sahi","pakka","sorted","scene","macha","machaa","op","gg","cap","nocap","legit",
        "flex","cringe","mid","peak","aura","stan","banger","bussin","delulu","salty","savage","wholesome","deadass",
        "finna","bestie","homie","vibing","bruh","bro","broski","fam"
    ));

    private static final Set<String> AN_ACRONYMS = new HashSet<>(Arrays.asList(
        "otp","sms","mba","faq","html","http","https","led","ngo","xml","sql","ssd","hdd","mri","mp3","rsvp","fbi","nfl","nba","hr"
    ));
    private static final Set<String> CURR_MODAL_SKIP = new HashSet<>(Arrays.asList(
        "let","make","help","will","would","should","could","may","might","must","can","did","does","doesn't","don't","didn't"
    ));

    /**
     * Two-word retroactive auto-punctuation and grammar fixes
     * ("were going" -> "we're going", "their is" -> "there is", "a hour" -> "an hour", etc.)
     * plus safety revert ("I'll effects" -> "ill effects"). Returns replacement for prevWord or null.
     */
    public static String contextualPrevWordFix(String langCode, String prevPrevWord, String prevWord, String currWord) {
        if (!"en".equals(langCode) || prevWord == null || prevWord.isEmpty() || currWord == null || currWord.isEmpty()) {
            return null;
        }
        String prevLow = prevWord.toLowerCase(Locale.US);
        String ppLow = prevPrevWord == null ? "" : prevPrevWord.toLowerCase(Locale.US).replaceAll("^[^a-z0-9']+|[^a-z0-9']+$", "");
        String curLow = currWord.toLowerCase(Locale.US).replaceAll("^[^a-z']+|[^a-z']+$", "");
        if (curLow.isEmpty()) return null;

        boolean prevAllCaps = prevWord.length() > 1 && prevWord.equals(prevWord.toUpperCase(Locale.US));
        boolean prevFirstCap = Character.isUpperCase(prevWord.charAt(0));

        // Safety revert when "ill" was converted to "I'll" before a noun/hyphen-style modifier
        if ("i'll".equals(prevLow) && ILL_NOUN_NEXT.contains(curLow)) {
            return prevFirstCap && prevWord.equals("I'll") && ppLow.isEmpty() ? "Ill" : "ill";
        }
        if (prevAllCaps) return null; // Never rewrite "ID", "ITS", "HELL", "WELL", etc.

        Set<String> uw = USER_WORDS.get("en");
        if (uw != null && uw.contains(prevLow)) return null;

        if ("were".equals(prevLow)) {
            boolean isVerbIng = curLow.length() >= 5 && curLow.endsWith("ing") && !NON_VERB_ING.contains(curLow);
            if (!WERE_PLURAL_PREV.contains(ppLow) && (WERE_CONTRACTION_NEXT.contains(curLow) || isVerbIng)) {
                return prevFirstCap ? "We're" : "we're";
            }
        } else if ("well".equals(prevLow)) {
            if (!WELL_ADVERB_PREV.contains(ppLow) && WELL_VERB_NEXT.contains(curLow)) {
                return prevFirstCap ? "We'll" : "we'll";
            }
        } else if ("id".equals(prevLow)) {
            if (!ID_NOUN_PREV.contains(ppLow) && MODAL_D_NEXT.contains(curLow)) {
                return "I'd";
            }
        } else if ("its".equals(prevLow)) {
            if ("time".equals(curLow) && ITS_TIME_BAD_PREV.contains(ppLow)) return null;
            if (ITS_CONTRACTION_NEXT.contains(curLow)) {
                return prevFirstCap ? "It's" : "it's";
            }
        } else if ("hell".equals(prevLow)) {
            if (!HELL_BAD_PREV.contains(ppLow) && THIRD_PERSON_VERB_NEXT.contains(curLow)) {
                return prevFirstCap ? "He'll" : "he'll";
            }
        } else if ("shell".equals(prevLow)) {
            if (!SHELL_BAD_PREV.contains(ppLow) && THIRD_PERSON_VERB_NEXT.contains(curLow)) {
                return prevFirstCap ? "She'll" : "she'll";
            }
        } else if ("shed".equals(prevLow)) {
            if (!SHED_BAD_PREV.contains(ppLow) && MODAL_D_NEXT.contains(curLow)) {
                return prevFirstCap ? "She'd" : "she'd";
            }
        } else if ("wed".equals(prevLow)) {
            if (!WED_BAD_PREV.contains(ppLow) && MODAL_D_NEXT.contains(curLow)) {
                return prevFirstCap ? "We'd" : "we'd";
            }
        } else if ("their".equals(prevLow)) {
            if ("is".equals(curLow) || "are".equals(curLow) || "was".equals(curLow) || "were".equals(curLow)) {
                return prevFirstCap ? "There" : "there";
            }
            if ("going".equals(curLow)) {
                return prevFirstCap ? "They're" : "they're";
            }
        } else if ("they're".equals(prevLow)) {
            if ("house".equals(curLow) || "home".equals(curLow) || "car".equals(curLow) || "phone".equals(curLow)) {
                return prevFirstCap ? "Their" : "their";
            }
        } else if ("your".equals(prevLow)) {
            if ("welcome".equals(curLow)) {
                return prevFirstCap ? "You're" : "you're";
            }
        } else if ("you're".equals(prevLow)) {
            if ("name".equals(curLow)) {
                return prevFirstCap ? "Your" : "your";
            }
        } else if ("to".equals(prevLow)) {
            if ("much".equals(curLow) || "many".equals(curLow)) {
                return prevFirstCap ? "Too" : "too";
            }
        } else if ("a".equals(prevLow) && curLow.length() >= 2) {
            boolean vowelSound = isVowel(curLow.charAt(0))
                || curLow.startsWith("hour") || curLow.startsWith("honest")
                || curLow.startsWith("honor") || curLow.startsWith("honour")
                || AN_ACRONYMS.contains(curLow);
            boolean skip = curLow.startsWith("uni") || curLow.startsWith("use") || curLow.startsWith("usu")
                || curLow.startsWith("eu") || "one".equals(curLow) || "once".equals(curLow)
                || "uk".equals(curLow) || "url".equals(curLow) || "upi".equals(curLow) || "usb".equals(curLow);
            if (vowelSound && !skip) {
                return prevFirstCap ? "An" : "an";
            }
        }
        return null;
    }

    /**
     * Context-aware grammar fix for the word just typed (currWord) given prevWord
     * (e.g. "he don't" -> "doesn't", "didn't went" -> "go", "could of" -> "have", "we was" -> "were").
     */
    public static String contextualCurrWordFix(String langCode, String prevPrevWord, String prevWord, String currWord) {
        if (!"en".equals(langCode) || prevWord == null || prevWord.isEmpty() || currWord == null || currWord.isEmpty()) {
            return null;
        }
        if (currWord.length() > 1 && currWord.equals(currWord.toUpperCase(Locale.US))) return null;
        String prevLow = prevWord.toLowerCase(Locale.US).replaceAll("^[^a-z0-9']+|[^a-z0-9']+$", "");
        String ppLow = prevPrevWord == null ? "" : prevPrevWord.toLowerCase(Locale.US).replaceAll("^[^a-z0-9']+|[^a-z0-9']+$", "");
        String curLow = currWord.toLowerCase(Locale.US);
        Set<String> uw = USER_WORDS.get("en");
        if (uw != null && uw.contains(curLow)) return null;

        boolean firstCap = Character.isUpperCase(currWord.charAt(0));
        String fix = null;
        if (("he".equals(prevLow) || "she".equals(prevLow) || "it".equals(prevLow)) && "don't".equals(curLow)) {
            fix = "doesn't";
        } else if ("didn't".equals(prevLow)) {
            if ("went".equals(curLow)) fix = "go";
            else if ("came".equals(curLow)) fix = "come";
            else if ("knew".equals(curLow)) fix = "know";
            else if ("saw".equals(curLow)) fix = "see";
            else if ("got".equals(curLow)) fix = "get";
            else if ("told".equals(curLow)) fix = "tell";
            else if ("said".equals(curLow)) fix = "say";
        } else if (("could".equals(prevLow) || "should".equals(prevLow) || "would".equals(prevLow)) && "of".equals(curLow)) {
            fix = "have";
        } else if ("i".equals(prevLow)) {
            if ("is".equals(curLow) || "are".equals(curLow)) fix = "am";
            else if ("seen".equals(curLow)) fix = "saw";
            else if ("done".equals(curLow)) fix = "did";
        } else if (("we".equals(prevLow) || "they".equals(prevLow) || "you".equals(prevLow)) && "was".equals(curLow)) {
            fix = "were";
        } else if ("everyone".equals(prevLow) && "are".equals(curLow)) {
            fix = "is";
        } else if (("has".equals(prevLow) || "have".equals(prevLow)) && "went".equals(curLow)) {
            fix = "gone";
        } else if (("he".equals(prevLow) || "she".equals(prevLow)) && "have".equals(curLow) && !CURR_MODAL_SKIP.contains(ppLow)) {
            fix = "has";
        }
        if (fix == null) return null;
        return firstCap ? (Character.toUpperCase(fix.charAt(0)) + fix.substring(1)) : fix;
    }

    /**
     * Geometric SHARK²-style Glide / Swipe-to-Type decoder using live key coordinates!
     * Resamples the raw finger polyline to N=20 evenly spaced points, selects candidate words
     * starting/ending near the swipe endpoints, scores both:
     *   - forward monotonic distance from word letters to path points
     *   - reverse coverage from path points to the word's key-to-key polyline segments
     * Handles messy real-world curves, accidental neighbor pass-throughs, slightly missed
     * start/end keys, and double letters ("hello", "good", "running", "letter").
     */
    public static List<String> predictGlidePath(
            String langCode,
            float[] rawX, float[] rawY, int pointCount,
            Map<Character, float[]> keyCoords, float keyUnit
    ) {
        if (pointCount < 2 || keyCoords == null || keyCoords.isEmpty() || keyUnit <= 1f) {
            return Collections.emptyList();
        }
        String code = (langCode == null || langCode.isEmpty()) ? "en" : langCode;
        Locale loc = "en".equals(code) ? Locale.US : Locale.ROOT;
        LangIndex index = CACHE.get(code);
        if (index == null) {
            index = "en".equals(code) ? FALLBACK_EN_INDEX : FALLBACK_CACHE.get(code);
            if (index == null) return Collections.emptyList();
        }

        // Compute arc length & reject tiny accidental wobbles (< 0.80 key widths)
        float[] cumLen = new float[pointCount];
        float totalLen = 0f;
        for (int i = 1; i < pointCount; i++) {
            float dx = rawX[i] - rawX[i - 1], dy = rawY[i] - rawY[i - 1];
            totalLen += (float) Math.hypot(dx, dy);
            cumLen[i] = totalLen;
        }
        if (totalLen < keyUnit * 0.80f) return Collections.emptyList();

        // Resample to N evenly spaced points normalized in keyUnit coordinates
        final int N = 28;
        float[] rx = new float[N];
        float[] ry = new float[N];
        int src = 0;
        float invU = 1f / keyUnit;
        for (int k = 0; k < N; k++) {
            float target = (totalLen * k) / (N - 1);
            while (src < pointCount - 2 && cumLen[src + 1] < target) src++;
            float segLen = cumLen[src + 1] - cumLen[src];
            float t = segLen > 1e-4f ? (target - cumLen[src]) / segLen : 0f;
            rx[k] = (rawX[src] + (rawX[src + 1] - rawX[src]) * t) * invU;
            ry[k] = (rawY[src] + (rawY[src + 1] - rawY[src]) * t) * invU;
        }

        float sx = rx[0], sy = ry[0], ex = rx[N - 1], ey = ry[N - 1];
        float normPathLen = totalLen * invU;

        // Normalize key coordinates once into keyUnit space
        Map<Character, float[]> nk = new HashMap<>(keyCoords.size() * 2);
        List<Map.Entry<Character, float[]>> startRanked = new ArrayList<>();
        Set<Character> endSet = new HashSet<>();
        for (Map.Entry<Character, float[]> e : keyCoords.entrySet()) {
            float[] p = e.getValue();
            float nx = p[0] * invU, ny = p[1] * invU;
            char ch = Character.toLowerCase(e.getKey());
            nk.put(ch, new float[]{nx, ny});
            float dStart = (float) Math.hypot(nx - sx, ny - sy);
            float dEnd = (float) Math.hypot(nx - ex, ny - ey);
            if (dStart <= 1.60f) startRanked.add(new AbstractMap.SimpleEntry<>(ch, new float[]{dStart}));
            if (dEnd <= 1.75f) endSet.add(ch);
        }
        if (startRanked.isEmpty() || endSet.isEmpty()) return Collections.emptyList();
        startRanked.sort(Comparator.comparingDouble(a -> a.getValue()[0]));

        // Check up to 3 nearest starting keys (covers slightly off-center thumb landings!)
        int maxStarts = Math.min(3, startRanked.size());
        float[] px = new float[24];
        float[] py = new float[24];
        float[] cumIdeal = new float[24];
        List<ScoredCand> cands = new ArrayList<>();

        for (int si = 0; si < maxStarts; si++) {
            char sc = startRanked.get(si).getKey();
            float startDist = startRanked.get(si).getValue()[0];
            int[] bucket = index.byFirst.get(sc);
            if (bucket == null) continue;
            int limit = Math.min(bucket.length, si == 0 ? 4500 : 1800);
            for (int bi = 0; bi < limit; bi++) {
                int i = bucket[bi];
                if (i > 15000) break;
                String wl = index.lowerWords[i];
                if (isExplicit(wl)) continue;
                int wLen = wl.length();
                if (wLen < 2 || wLen > 20) continue;
                char ec = wl.charAt(wLen - 1);
                if (!endSet.contains(ec)) continue;

                // Build collapsed key-center polyline + cumulative arc length (merges double letters like "ll", "oo")
                int pn = 0;
                float idealLen = 0f;
                boolean ok = true;
                char prevC = 0;
                for (int k = 0; k < wLen; k++) {
                    char wc = wl.charAt(k);
                    if (k > 0 && wc == prevC) continue;
                    prevC = wc;
                    float[] pt = nk.get(wc);
                    if (pt == null) { ok = false; break; }
                    px[pn] = pt[0]; py[pn] = pt[1];
                    if (pn > 0) idealLen += (float) Math.hypot(px[pn] - px[pn - 1], py[pn] - py[pn - 1]);
                    cumIdeal[pn] = idealLen;
                    pn++;
                }
                if (!ok || pn < 2 || idealLen < 1e-4f) continue;

                // Strong path-length filter (stops short words like "tow"/"me"/"bail" beating "tomorrow"/"message"/"beautiful"!)
                if (normPathLen > 3.2f && idealLen < normPathLen * 0.48f) continue;
                if (idealLen > normPathLen * 2.15f + 2.2f) continue;

                float endDist = (float) Math.hypot(px[pn - 1] - ex, py[pn - 1] - ey);
                if (startDist > 1.55f || endDist > 1.70f) continue;

                // 1. Arc-length-guided monotonic letter-to-path alignment (prevents self-crossing jumps to end!)
                int curT = 0;
                float fwdSum = 0f;
                float maxLetterDist = 0f;
                float invIdeal = 1f / idealLen;
                for (int k = 0; k < pn; k++) {
                    float expT = cumIdeal[k] * invIdeal * (N - 1);
                    int lo = Math.max(curT, (int) Math.floor(expT) - 7);
                    int hi = Math.min(N - 1, (int) Math.ceil(expT) + 7);
                    if (k == 0) { lo = 0; hi = Math.min(4, N - 1); }
                    if (k == pn - 1) { lo = Math.max(curT, N - 4); hi = N - 1; }
                    if (lo > hi) lo = hi = Math.min(N - 1, curT);
                    float bestAdj = Float.MAX_VALUE;
                    int bestT = lo;
                    float bestRealD = Float.MAX_VALUE;
                    for (int t = lo; t <= hi; t++) {
                        float dx = rx[t] - px[k], dy = ry[t] - py[k];
                        float d = (float) Math.hypot(dx, dy);
                        float adj = d + Math.abs(t - expT) * 0.14f;
                        if (adj < bestAdj) { bestAdj = adj; bestT = t; bestRealD = d; }
                    }
                    fwdSum += bestRealD;
                    if (bestRealD > maxLetterDist) maxLetterDist = bestRealD;
                    curT = bestT;
                }
                if (maxLetterDist > 2.20f) continue;
                float fwdAvg = fwdSum / pn;

                // 2. Monotonic reverse path-to-segment coverage (local window prevents premature jump on self-crossing words like "tomorrow"!)
                float revSum = 0f;
                float revMax = 0f;
                int curS = 0;
                for (int t = 0; t < N; t++) {
                    float bestSeg = distPointToSeg(rx[t], ry[t], px[curS], py[curS], px[curS + 1], py[curS + 1]);
                    int bestS = curS;
                    int sMax = Math.min(pn - 1, curS + 3);
                    for (int s = curS + 1; s < sMax; s++) {
                        float sd = distPointToSeg(rx[t], ry[t], px[s], py[s], px[s + 1], py[s + 1]);
                        if (sd + 0.02f < bestSeg) { bestSeg = sd; bestS = s; }
                    }
                    curS = bestS;
                    revSum += bestSeg;
                    if (bestSeg > revMax) revMax = bestSeg;
                }
                float revAvg = revSum / N;
                if (revAvg > 1.85f || revMax > 3.8f) continue;

                // 3. Balanced path-length ratio + mild frequency tie-break
                float lenDiff = Math.abs(idealLen - normPathLen) / Math.max(1.5f, normPathLen);
                double score = startDist * 1.35
                    + endDist * 1.35
                    + fwdAvg * 2.25
                    + revAvg * 2.35
                    + revMax * 0.90
                    + maxLetterDist * 0.85
                    + lenDiff * 2.40
                    + Math.log1p(i) * 0.125;
                cands.add(new ScoredCand(index.words[i], wl, i, fwdAvg, score));
            }
        }
        cands.sort(Comparator.comparingDouble(a -> a.score));
        List<String> out = new ArrayList<>(3);
        for (int i = 0; i < cands.size() && out.size() < 3; i++) {
            String w = cands.get(i).word;
            if (!out.contains(w)) out.add(w);
        }
        return out;
    }

    private static float distPointToSeg(float px, float py, float ax, float ay, float bx, float by) {
        float vx = bx - ax, vy = by - ay;
        float len2 = vx * vx + vy * vy;
        if (len2 < 1e-5f) return (float) Math.hypot(px - ax, py - ay);
        float t = ((px - ax) * vx + (py - ay) * vy) / len2;
        t = Math.max(0f, Math.min(1f, t));
        return (float) Math.hypot(px - (ax + t * vx), py - (ay + t * vy));
    }

    /**
     * Fast Glide / Swipe-to-Type fallback matcher (key-sequence only).
     * Scores dictionary words whose start/end keys match the traversed key sequence
     * and whose letters appear in order (handling double letters automatically!).
     */
    public static List<String> predictGlide(String langCode, String rawSeq) {
        String code = (langCode == null || langCode.isEmpty()) ? "en" : langCode;
        if (rawSeq == null || rawSeq.length() < 2) return Collections.emptyList();
        Locale loc = "en".equals(code) ? Locale.US : Locale.ROOT;
        String seq = rawSeq.toLowerCase(loc);
        // Deduplicate consecutive identical chars
        StringBuilder sb = new StringBuilder(seq.length());
        for (int i = 0; i < seq.length(); i++) {
            char c = seq.charAt(i);
            if (sb.length() == 0 || sb.charAt(sb.length() - 1) != c) sb.append(c);
        }
        String collapsed = sb.toString();
        if (collapsed.length() < 2) return Collections.emptyList();

        LangIndex index = CACHE.get(code);
        if (index == null) {
            index = "en".equals(code) ? FALLBACK_EN_INDEX : null;
            if (index == null) return Collections.emptyList();
        }

        char startC = collapsed.charAt(0);
        char endC = collapsed.charAt(collapsed.length() - 1);
        int[] bucket = index.byFirst.get(startC);
        if (bucket == null) return Collections.emptyList();

        List<ScoredCand> matches = new ArrayList<>();
        boolean isLatin = isLatinScript(code);
        int maxRank = Math.min(bucket.length, 6000);
        for (int bi = 0; bi < maxRank; bi++) {
            int i = bucket[bi];
            if (i > 15000) break;
            String wl = index.lowerWords[i];
            if (isExplicit(wl)) continue;
            int wLen = wl.length();
            if (wLen < 2 || wLen > collapsed.length() + 3 || wLen < collapsed.length() - 4) continue;
            char wEnd = wl.charAt(wLen - 1);
            if (wEnd != endC) {
                if (!isLatin || keySubCost(wEnd, endC) > 0.6f) continue;
            }
            // Match word characters in order against collapsed swipe path
            int p = 0;
            int missed = 0;
            float penalty = 0f;
            int maxMiss = wLen >= 7 ? 2 : 1;
            for (int k = 0; k < wLen; k++) {
                char wc = wl.charAt(k);
                if (k > 0 && wc == wl.charAt(k - 1)) continue; // double letter allowed on 1 pass!
                int found = collapsed.indexOf(wc, p);
                if (found >= 0) {
                    penalty += (found - p) * 0.36f;
                    p = found + 1;
                } else {
                    missed++;
                    if (missed > maxMiss) break;
                    penalty += 0.95f;
                }
            }
            if (missed > maxMiss) continue;
            // Reward exact end letter + tighter path coverage + matching word length + frequency
            if (wEnd != endC) penalty += 0.9f;
            int extraTail = collapsed.length() - p;
            penalty += Math.max(0, extraTail) * 0.45f;
            penalty += Math.abs(wLen - collapsed.length()) * 0.22f;
            double score = penalty * 400.0 + Math.log1p(i) * 85.0;
            matches.add(new ScoredCand(index.words[i], wl, i, penalty, score));
        }
        matches.sort(Comparator.comparingDouble(a -> a.score));
        List<String> out = new ArrayList<>();
        for (int i = 0; i < Math.min(3, matches.size()); i++) {
            out.add(matches.get(i).word);
        }
        return out;
    }

    public static List<String> suggest(String before) {
        return analyze(before, "en").suggestions;
    }

    public static Result analyze(String before) {
        return analyze(before, "en");
    }

    public static Result analyze(String before, String langCode) {
        String code = (langCode == null || langCode.isEmpty()) ? "en" : langCode;
        if (!"en".equals(code)) {
            return analyzeNonEnglish(before, code);
        }

        LangIndex index = CACHE.get("en");
        if (index == null) {
            loadLangAsync("en");
            index = FALLBACK_EN_INDEX;
        }

        if (before == null || before.trim().isEmpty()) {
            return new Result(Arrays.asList("I'm", "I", "The"), 1, null);
        }
        char lastCh = before.charAt(before.length() - 1);
        if (Character.isWhitespace(lastCh)) {
            String trimmed = before.trim();
            String[] parts = trimmed.split("\\s+");
            String lw = parts[parts.length - 1].toLowerCase(Locale.US).replaceAll("[^a-z']", "");
            List<String> next = NEXT.get(lw);
            if (next != null) {
                return new Result(Arrays.asList(next.get(0), next.get(1), next.get(2)), 1, null);
            }
            return new Result(Arrays.asList("the", "to", "and"), 1, null);
        }

        // Extract active word token immediately before cursor
        String[] parts = before.split("\\s+");
        String rawToken = parts[parts.length - 1];
        String cleanToken = rawToken.replaceAll("^[^A-Za-z']+|[^A-Za-z']+$", "");
        if (cleanToken.isEmpty()) {
            return new Result(Arrays.asList("I'm", "I", "The"), 1, null);
        }

        String prevWord = parts.length >= 2 ? parts[parts.length - 2] : "";
        String low = cleanToken.toLowerCase(Locale.US);
        boolean firstCap = Character.isUpperCase(cleanToken.charAt(0));
        boolean allCaps = cleanToken.length() > 1 && cleanToken.equals(cleanToken.toUpperCase(Locale.US));

        return analyzeWithIndex(code, index, cleanToken, low, prevWord, firstCap, allCaps, true, null);
    }

    private static Result analyzeNonEnglish(String before, String langCode) {
        List<String> defs = MultiLangPredictions.DEFAULTS.getOrDefault(langCode, Arrays.asList("Hello", "OK", "Thanks"));
        if (before == null || before.trim().isEmpty() || Character.isWhitespace(before.charAt(before.length() - 1))) {
            return new Result(defs, 1, null);
        }

        String[] parts = before.split("\\s+");
        String rawToken = parts[parts.length - 1];
        String cleanToken = rawToken.replaceAll("^[^\\p{L}\\p{M}']+|[^\\p{L}\\p{M}']+$", "");
        if (cleanToken.isEmpty()) {
            return new Result(defs, 1, null);
        }

        LangIndex index = CACHE.get(langCode);
        if (index == null) {
            loadLangAsync(langCode);
            index = FALLBACK_CACHE.computeIfAbsent(langCode, k -> {
                String[] dict = MultiLangPredictions.DICTS.get(k);
                return dict != null ? new LangIndex(k, Arrays.asList(dict)) : null;
            });
            if (index == null) return new Result(Arrays.asList("", cleanToken, ""), 1, null);
        }

        String low = cleanToken.toLowerCase(Locale.ROOT);
        boolean firstCap = Character.isUpperCase(cleanToken.charAt(0));
        boolean allCaps = cleanToken.length() > 1 && cleanToken.equals(cleanToken.toUpperCase(Locale.ROOT)) && !cleanToken.equals(low);
        Map<String, String> fixes = MultiLangPredictions.FIXES.get(langCode);
        return analyzeWithIndex(langCode, index, cleanToken, low, "", firstCap, allCaps, isLatinScript(langCode), fixes);
    }

    private static boolean isLatinScript(String code) {
        return "en".equals(code) || "es".equals(code) || "fr".equals(code) || "de".equals(code)
            || "pt".equals(code) || "it".equals(code) || "tr".equals(code) || "id".equals(code);
    }

    private static class ScoredCand {
        final String word;
        final String lower;
        final int rank;
        final float editCost;
        final double score;
        ScoredCand(String word, String lower, int rank, float editCost, double score) {
            this.word = word; this.lower = lower; this.rank = rank; this.editCost = editCost; this.score = score;
        }
    }

    private static Result analyzeWithIndex(
            String langCode, LangIndex index,
            String cleanToken, String low, String prevWord,
            boolean firstCap, boolean allCaps,
            boolean latinQwerty, Map<String, String> customFixes
    ) {
        Set<String> userWords = USER_WORDS.get(langCode);
        boolean inUserDict = userWords != null && userWords.contains(low);
        boolean inSlang = "en".equals(langCode) && SLANG_WORDS.contains(low);
        Integer exactRank = index.rankMap.get(low);
        boolean exactValid = (exactRank != null) || inUserDict || inSlang;

        // 1. Direct autocorrect / contraction / proper-noun annotation hit
        String directFix = "en".equals(langCode)
            ? AUTOCORRECT.get(low)
            : (customFixes != null ? customFixes.get(low) : null);
        boolean isContextFix = false;
        if ("en".equals(langCode) && directFix == null && !inUserDict && !inSlang && !allCaps) {
            String prevLow = prevWord == null ? "" : prevWord.toLowerCase(Locale.US).replaceAll("^[^a-z0-9']+|[^a-z0-9']+$", "");
            if ("ill".equals(low) && (prevLow.isEmpty() || !ILL_ADJ_PREV.contains(prevLow))) {
                directFix = "I'll";
                isContextFix = true;
            } else if ("ms".equals(low) && (prevLow.isEmpty() || !Character.isDigit(prevLow.charAt(prevLow.length() - 1)))) {
                directFix = "Ms.";
                isContextFix = true;
            }
        }
        if (directFix != null && isExplicit(directFix)) directFix = null;
        if (directFix != null) {
            String casedFix = matchCase(directFix, firstCap, allCaps, cleanToken, langCode);
            if (casedFix.equals(cleanToken)) directFix = null;
        }
        if (exactRank != null && exactRank <= 55000 && directFix != null && !"i".equals(low) && !isContextFix && !AUTOCORRECT.containsKey(low)) {
            directFix = null;
        }
        // Don't auto-overwrite a word the user explicitly taught or a clean slang word!
        if ((inUserDict || inSlang) && directFix != null && !"i".equals(low)) directFix = null;

        // 2. Prefix completion hits (bucketed by first 1-2 chars -> instant!)
        int L = low.length();
        int[] pBucket = L >= 2 ? index.byPrefix2.get(low.substring(0, 2)) : index.byFirst.get(low.charAt(0));
        List<ScoredCand> prefixCands = new ArrayList<>();
        if (pBucket != null) {
            int pScan = 0;
            for (int i : pBucket) {
                if (++pScan > 1800) break;
                String wl = index.lowerWords[i];
                if (wl.length() <= L || !wl.startsWith(low)) continue;
                if (isExplicit(wl)) continue;
                int lenDiff = wl.length() - L;
                // Keep completions reasonably close in length unless query is very short
                if (L >= 5 && lenDiff > 9) continue;
                double sc = lenDiff * 85.0 + Math.log1p(i) * 155.0;
                prefixCands.add(new ScoredCand(index.words[i], wl, i, 0f, sc));
            }
            prefixCands.sort(Comparator.comparingDouble(a -> a.score));
        }

        // Surface matching clean global & Hinglish slang completions for >= 2 chars
        if ("en".equals(langCode) && L >= 2) {
            for (String sl : SLANG_WORDS) {
                if (sl.length() > L && sl.startsWith(low) && !isExplicit(sl)) {
                    boolean dup = false;
                    for (ScoredCand sc : prefixCands) {
                        if (sc.lower.equals(sl)) { dup = true; break; }
                    }
                    if (!dup) {
                        prefixCands.add(new ScoredCand(sl, sl, 1800, 0f, (sl.length() - L) * 75.0 + 350.0));
                    }
                }
            }
            prefixCands.sort(Comparator.comparingDouble(a -> a.score));
        }

        // Also include personal user words that start with low
        if (userWords != null) {
            List<String> uwSnap;
            synchronized (userWords) { uwSnap = new ArrayList<>(userWords); }
            for (String uw : uwSnap) {
                if (uw.length() > L && uw.startsWith(low) && !isExplicit(uw)) {
                    prefixCands.add(0, new ScoredCand(uw, uw, 0, 0f, (uw.length() - L) * 90.0 - 200.0));
                }
            }
        }

        // 3. Fuzzy keyboard-proximity Damerau-Levenshtein matches (when NOT an exact common valid word & L >= 3!)
        // byFirst buckets are strictly disjoint, so a tiny bitmask guarantees zero duplicates with zero HashSet allocations.
        List<ScoredCand> fuzzyCands = new ArrayList<>();
        boolean treatAsTypoCandidate = !exactValid || (exactRank != null && exactRank > 55000 && !inUserDict && !inSlang);
        if (treatAsTypoCandidate && L >= 3) {
            int maxDist = L <= 4 ? 1 : (L <= 7 ? 2 : 3);
            float maxCost = L == 3 ? 1.15f : (L == 4 ? 1.32f : (L <= 7 ? 2.25f : 2.95f));
            int rankLimit = L <= 4 ? 12000 : 28000;

            List<int[]> buckets = new ArrayList<>(8);
            List<Integer> bucketCaps = new ArrayList<>(8);
            long seenMask = 0L;
            char c0 = low.charAt(0);
            int[] b0 = index.byFirst.get(c0);
            if (b0 != null) {
                buckets.add(b0); bucketCaps.add(3500);
                if (c0 >= 'a' && c0 <= 'z') seenMask |= (1L << (c0 - 'a'));
            }
            char c1 = low.charAt(1);
            if (c1 != c0) {
                int[] b1 = index.byFirst.get(c1);
                if (b1 != null) {
                    buckets.add(b1); bucketCaps.add(1800);
                    if (c1 >= 'a' && c1 <= 'z') seenMask |= (1L << (c1 - 'a'));
                }
            }
            // First-key fat-finger neighbors on QWERTY (skip already added buckets)
            if (latinQwerty) {
                for (char nb : adjacentKeys(c0)) {
                    int bit = (nb >= 'a' && nb <= 'z') ? (1 << (nb - 'a')) : 0;
                    if (bit != 0 && (seenMask & bit) != 0) continue;
                    int[] bn = index.byFirst.get(nb);
                    if (bn != null) {
                        buckets.add(bn); bucketCaps.add(1000);
                        seenMask |= bit;
                    }
                }
            }

            for (int bi = 0; bi < buckets.size(); bi++) {
                int[] bucket = buckets.get(bi);
                int cap = Math.min(bucket.length, bucketCaps.get(bi));
                for (int j = 0; j < cap; j++) {
                    int i = bucket[j];
                    if (i > rankLimit) break; // byFirst arrays are sorted by frequency rank!
                    String wl = index.lowerWords[i];
                    int wLen = wl.length();
                    if (Math.abs(wLen - L) > maxDist) continue;
                    if (isExplicit(wl)) continue;

                    float d = weightedDamerauLevenshtein(low, wl, maxCost, latinQwerty);
                    if (d <= 0f || d > maxCost) continue;

                    int cp = commonPrefix(low, wl);
                    int cs = commonSuffix(low, wl);
                    int absDiff = Math.abs(wLen - L);
                    double shorterPen = (wLen < L) ? (L - wLen) * 145.0 : 0.0;
                    double firstBonus = (wl.charAt(0) == c0) ? -140.0 : 0.0;
                    double score = d * 1000.0
                        + absDiff * 175.0
                        + shorterPen
                        + firstBonus
                        - cp * 115.0
                        - cs * 60.0
                        + Math.log1p(i) * 95.0;
                    fuzzyCands.add(new ScoredCand(index.words[i], wl, i, d, score));
                }
            }
            fuzzyCands.sort(Comparator.comparingDouble(a -> a.score));
        }

        // Compose 3 distraction-free chips — ZERO filler small words ("the", "and", "to", "Hello") while typing!
        String left = "";
        String center = cleanToken;
        String right = "";
        String autoTarget = null;
        List<String> extrasPool = new ArrayList<>();

        if (directFix != null) {
            center = matchCase(directFix, firstCap, allCaps, cleanToken, langCode);
            autoTarget = center;
            left = cleanToken;
            for (ScoredCand p : prefixCands) {
                if (p.rank < 4500) extrasPool.add(p.word);
            }
            for (ScoredCand f : fuzzyCands) {
                if (f.rank < 4500 && f.editCost <= 1.1f) extrasPool.add(f.word);
            }
        } else if (exactValid && !(exactRank != null && exactRank > 55000 && !inUserDict && !fuzzyCands.isEmpty() && fuzzyCands.get(0).rank < 2000 && fuzzyCands.get(0).editCost <= 0.75f)) {
            // User typed a valid complete word! Keep it in CENTER (do NOT overwrite on Space!)
            // Show only genuine LONGER extensions (or an ambiguous apostrophe contraction chip like we're/we'll/I'd/it's)!
            center = (exactRank != null && !firstCap && !allCaps && index.words[exactRank].equals("I"))
                ? "I" : cleanToken;
            String ambig = "en".equals(langCode) && !allCaps ? AMBIGUOUS_CONTRACTIONS.get(low) : null;
            if (ambig != null) {
                left = matchCase(ambig, firstCap, false, cleanToken, langCode);
                if (!prefixCands.isEmpty()) right = matchCase(prefixCands.get(0).word, firstCap, allCaps, cleanToken, langCode);
            } else {
                if (!prefixCands.isEmpty()) left = matchCase(prefixCands.get(0).word, firstCap, allCaps, cleanToken, langCode);
                if (prefixCands.size() > 1) right = matchCase(prefixCands.get(1).word, firstCap, allCaps, cleanToken, langCode);
            }
        } else if (!prefixCands.isEmpty() || !fuzzyCands.isEmpty()) {
            ScoredCand bestPrefix = prefixCands.isEmpty() ? null : prefixCands.get(0);
            ScoredCand bestFuzzy = fuzzyCands.isEmpty() ? null : fuzzyCands.get(0);

            boolean preferFuzzy = false;
            if (bestPrefix == null) {
                preferFuzzy = true;
            } else if (bestFuzzy != null) {
                int pLenDiff = bestPrefix.lower.length() - L;
                if (bestFuzzy.editCost <= 1.25f && bestFuzzy.rank < 6000
                        && (bestPrefix.rank > bestFuzzy.rank * 4 || pLenDiff >= 3)) {
                    preferFuzzy = true;
                } else if (bestPrefix.rank > 12000 && bestFuzzy.rank < 2500 && bestFuzzy.editCost <= 1.0f) {
                    preferFuzzy = true;
                } else if (bestFuzzy.editCost <= 0.65f && bestFuzzy.rank < 4000
                        && (pLenDiff >= 2 || bestPrefix.rank > 6000)) {
                    preferFuzzy = true;
                }
            }

            left = cleanToken;
            if (preferFuzzy) {
                center = matchCase(bestFuzzy.word, firstCap, allCaps, cleanToken, langCode);
                // Auto-correct on Space when confident & similar length (never emit explicit words!)
                if (!isExplicit(bestFuzzy.lower)
                    && bestFuzzy.editCost <= 2.4f
                    && Math.abs(bestFuzzy.lower.length() - L) <= 2
                    && bestFuzzy.rank < 28000) {
                    autoTarget = center;
                }
                for (int k = 1; k < fuzzyCands.size() && k < 5; k++) {
                    ScoredCand fc = fuzzyCands.get(k);
                    if (fc.rank < 10000 && fc.editCost <= bestFuzzy.editCost + 0.85f) extrasPool.add(fc.word);
                }
                for (int k = 0; k < prefixCands.size() && k < 3; k++) {
                    if (prefixCands.get(k).rank < 6000) extrasPool.add(prefixCands.get(k).word);
                }
            } else {
                center = matchCase(bestPrefix.word, firstCap, allCaps, cleanToken, langCode);
                for (int k = 1; k < prefixCands.size() && k < 5; k++) extrasPool.add(prefixCands.get(k).word);
                for (int k = 0; k < fuzzyCands.size() && k < 3; k++) {
                    ScoredCand fc = fuzzyCands.get(k);
                    if (fc.editCost <= 0.95f && fc.rank < 3500) extrasPool.add(fc.word);
                }
            }
        }

        // Fill right slot from extrasPool without duplicates (leave "" if nothing genuinely close!)
        if (!extrasPool.isEmpty()) {
            for (String cand : extrasPool) {
                if (isExplicit(cand)) continue;
                String mc = matchCase(cand, firstCap, allCaps, cleanToken, langCode);
                if (!mc.equalsIgnoreCase(center) && !mc.equalsIgnoreCase(left)) {
                    right = mc;
                    break;
                }
            }
        }

        // Final safety guard: never recommend an explicit word in any chip slot or autoTarget
        if (autoTarget != null && isExplicit(autoTarget)) autoTarget = null;
        if (!left.equals(cleanToken) && isExplicit(left)) left = "";
        if (!center.equals(cleanToken) && isExplicit(center)) center = cleanToken;
        if (!right.equals(cleanToken) && isExplicit(right)) right = "";

        // Clean up duplicate left/center if e.g. directFix only differs in case
        if (left.equals(center)) left = "";
        if (right.equals(center) || right.equals(left)) right = "";

        String[] tags = new String[]{"", "", ""};
        if (directFix != null && autoTarget != null) {
            tags[1] = classifyAnnotation(cleanToken, autoTarget);
        } else if (autoTarget != null) {
            tags[1] = "AUTO";
        } else if (inUserDict && center.equals(cleanToken) && exactRank == null) {
            tags[1] = "MY";
        }
        if (!left.isEmpty() && userWords != null && userWords.contains(left.toLowerCase(Locale.ROOT))) {
            tags[0] = "MY";
        }
        if (!right.isEmpty() && userWords != null && userWords.contains(right.toLowerCase(Locale.ROOT))) {
            tags[2] = "MY";
        }

        return new Result(Arrays.asList(left, center, right), 1, autoTarget, tags);
    }

    private static String classifyAnnotation(String raw, String target) {
        if (target.endsWith(".") && !raw.endsWith(".")) return "ABBR";
        if (target.contains("'") && !raw.contains("'")) return "’";
        if (raw.equalsIgnoreCase(target) && !raw.equals(target)) return "Aa";
        return "AUTO";
    }

    private static int commonPrefix(String a, String b) {
        int n = Math.min(a.length(), b.length());
        int i = 0;
        while (i < n && a.charAt(i) == b.charAt(i)) i++;
        return i;
    }

    private static int commonSuffix(String a, String b) {
        int m = a.length(), n = b.length(), lim = Math.min(m, n), i = 0;
        while (i < lim && a.charAt(m - 1 - i) == b.charAt(n - 1 - i)) i++;
        return i;
    }

    private static boolean isVowel(char c) {
        return c == 'a' || c == 'e' || c == 'i' || c == 'o' || c == 'u';
    }

    private static String matchCase(String suggestion, boolean firstCap, boolean allCaps, String raw, String lang) {
        if ("en".equals(lang) && (suggestion.equals("I") || suggestion.startsWith("I'"))) return suggestion;
        // Preserve intentional mixed-case brands ("WhatsApp", "YouTube", "iPhone") and dotted abbreviations
        if ("en".equals(lang) && (suggestion.equals("WhatsApp") || suggestion.equals("YouTube")
                || suggestion.equals("iPhone") || suggestion.equals("e.g.") || suggestion.equals("i.e.")
                || suggestion.equals("vs.") || suggestion.equals("etc.") || suggestion.equals("approx.")
                || suggestion.equals("dept.") || suggestion.equals("govt.") || suggestion.equals("esp."))) {
            return allCaps && raw.length() > 1 ? suggestion.toUpperCase(Locale.US) : suggestion;
        }
        Locale loc = "en".equals(lang) ? Locale.US : Locale.ROOT;
        if (allCaps && raw.length() > 1) return suggestion.toUpperCase(loc);
        if (firstCap && !suggestion.isEmpty() && Character.isLowerCase(suggestion.charAt(0))) {
            return Character.toUpperCase(suggestion.charAt(0)) + suggestion.substring(1);
        }
        return suggestion;
    }

    /**
     * Bounded QWERTY-proximity weighted Damerau-Levenshtein (Optimal String Alignment).
     * Rewards adjacent keys (0.55), transpositions (0.60), double letters (0.62), and missing vowels (0.78).
     */
    private static float weightedDamerauLevenshtein(String a, String b, float maxCost, boolean qwerty) {
        int m = a.length(), n = b.length();
        float[][] dp = (m < 44 && n < 44) ? DP_BUF.get() : new float[m + 1][n + 1];
        for (int i = 0; i <= m; i++) dp[i][0] = i;
        for (int j = 0; j <= n; j++) dp[0][j] = j;

        for (int i = 1; i <= m; i++) {
            char ca = a.charAt(i - 1);
            float rowMin = maxCost + 1f;
            for (int j = 1; j <= n; j++) {
                char cb = b.charAt(j - 1);
                float subCost = (ca == cb) ? 0f : (qwerty ? keySubCost(ca, cb) : 1.0f);
                float delCost = (i > 1 && ca == a.charAt(i - 2)) ? 0.62f : ((qwerty && isVowel(ca)) ? 0.78f : 1.0f);
                float insCost = (j > 1 && cb == b.charAt(j - 2)) ? 0.62f : ((qwerty && isVowel(cb)) ? 0.78f : 1.0f);

                float v = dp[i - 1][j - 1] + subCost;
                float del = dp[i - 1][j] + delCost;
                if (del < v) v = del;
                float ins = dp[i][j - 1] + insCost;
                if (ins < v) v = ins;

                if (i > 1 && j > 1 && ca == b.charAt(j - 2) && a.charAt(i - 2) == cb) {
                    float trans = dp[i - 2][j - 2] + 0.60f;
                    if (trans < v) v = trans;
                }
                dp[i][j] = v;
                if (v < rowMin) rowMin = v;
            }
            if (rowMin > maxCost) return maxCost + 1f;
        }
        return dp[m][n];
    }
}
