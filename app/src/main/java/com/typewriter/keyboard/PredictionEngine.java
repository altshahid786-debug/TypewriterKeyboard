package com.typewriter.keyboard;

import java.util.*;

/**
 * Rich client-side word completion, typo autocorrect, contraction fixer,
 * and next-word prediction engine (zero network calls, instant lookup).
 */
public class PredictionEngine {

    public static class Result {
        public final List<String> suggestions; // 3 chips: [left, center/primary, right]
        public final int primaryIndex;         // index highlighted in toolbar (usually 1)
        public final String autoCorrectTarget; // non-null if pressing Space should auto-replace current word

        public Result(List<String> suggestions, int primaryIndex, String autoCorrectTarget) {
            this.suggestions = suggestions;
            this.primaryIndex = primaryIndex;
            this.autoCorrectTarget = autoCorrectTarget;
        }
    }

    // Frequency-ordered common English + everyday chat words (~1,000+ high-value words)
    private static final String[] DICT_WORDS = {
        "the","be","to","of","and","a","in","that","have","I","it","for","not","on","with","he","as","you","do","at",
        "this","but","his","by","from","they","we","say","her","she","or","an","will","my","one","all","would","there",
        "their","what","so","up","out","if","about","who","get","which","go","me","when","make","can","like","time",
        "no","just","him","know","take","people","into","year","your","good","some","could","them","see","other","than",
        "then","now","look","only","come","its","over","think","also","back","after","use","two","how","our","work",
        "first","well","way","even","new","want","because","any","these","give","day","most","us","is","are","was",
        "were","been","has","had","did","does","done","doing","going","getting","making","looking","thinking","coming",
        "hello","hey","hi","morning","afternoon","evening","night","tonight","today","tomorrow","yesterday","weekend",
        "week","month","always","never","sometimes","usually","maybe","sure","yes","yeah","yep","nope","okay","ok",
        "please","thank","thanks","thankful","sorry","excuse","welcome","awesome","great","amazing","wonderful",
        "beautiful","pretty","cute","nice","cool","sweet","kind","happy","excited","proud","glad","funny","laugh",
        "love","lovely","loved","loving","miss","missed","missing","care","heart","forever","together","always",
        "friend","friends","friendship","family","brother","sister","mother","father","parents","home","house","room",
        "school","college","class","office","meeting","project","report","email","message","messages","text","texting",
        "call","calling","called","phone","mobile","number","address","location","place","city","country","travel",
        "trip","flight","train","bus","car","drive","driving","road","street","traffic","wait","waiting","ready",
        "arrive","arrived","leaving","left","stay","staying","meet","meeting","soon","later","early","late","fast",
        "slow","quick","quickly","easy","easily","hard","busy","free","available","possible","probably","definitely",
        "actually","really","truly","completely","totally","especially","already","still","again","before","during",
        "between","through","without","within","under","above","around","along","behind","across","towards","against",
        "something","anything","everything","nothing","someone","anyone","everyone","nobody","somewhere","anywhere",
        "everywhere","remember","forget","forgot","understand","believe","wonder","suppose","decide","decided",
        "choose","chosen","change","changed","update","updated","check","checked","checking","send","sending","sent",
        "receive","received","receiving","reply","replied","answer","question","problem","solution","help","helping",
        "helped","support","need","needed","needs","should","must","might","though","although","however","therefore",
        "since","until","while","where","whether","either","neither","both","each","every","many","much","more","less",
        "few","little","lot","lots","several","enough","different","same","similar","important","special","perfect",
        "correct","wrong","right","true","false","real","really","better","best","worse","worst","bigger","biggest",
        "smaller","smallest","longer","shorter","higher","lower","faster","closer","farther","older","younger",
        "morning","breakfast","lunch","dinner","coffee","tea","water","juice","food","hungry","thirsty","tasty","delicious",
        "pizza","burger","rice","bread","fruit","mango","apple","cake","chocolate","ice","cream","restaurant","order",
        "ordered","money","price","cost","pay","paid","payment","buy","bought","shop","shopping","store","market",
        "game","games","play","playing","played","win","winner","won","lose","lost","team","match","score","cricket",
        "football","movie","movies","watch","watching","watched","video","videos","music","song","songs","listen",
        "listening","heard","sound","audio","photo","photos","picture","pictures","image","camera","share","shared",
        "post","posted","story","status","comment","follow","like","liked","download","downloaded","upload","uploaded",
        "install","installed","open","opened","close","closed","save","saved","delete","deleted","copy","copied","paste",
        "pasted","edit","edited","search","searching","find","found","show","showing","start","started","starting",
        "stop","stopped","finish","finished","build","building","built","create","created","design","write","writing",
        "written","wrote","read","reading","speak","speaking","spoke","talk","talking","talked","tell","telling","told",
        "ask","asking","asked","hear","feel","feeling","felt","seem","seems","keep","keeping","kept","hold","holding",
        "bring","brought","begin","began","follow","turn","turned","move","moving","live","living","sleep","sleeping",
        "slept","wake","awake","dream","dreams","health","healthy","hospital","doctor","medicine","weather","rain",
        "raining","sunny","hot","cold","warm","cool","wind","storm","morning","sun","moon","star","stars","sky",
        "nature","flower","flowers","tree","garden","park","beach","mountain","river","ocean","world","earth","life",
        "light","dark","bright","color","colors","colour","theme","themes","white","black","red","blue","green","yellow",
        "pink","purple","orange","brown","silver","gold","brass","ivory","gray","grey","clean","dirty","open","closed",
        "strong","weak","safe","danger","quiet","loud","calm","peace","trust","truth","honest","respect","brave","smart",
        "clever","simple","modern","classic","vintage","style","stylish","typewriter","keyboard","key","keys","button",
        "screen","settings","option","options","feature","features","language","languages","translate","translation",
        "clipboard","emoji","emojis","sticker","stickers","ghost","sound","haptic","custom","version","release","github",
        "android","iphone","app","apps","website","internet","online","offline","wifi","battery","charge","charger",
        "birthday","party","celebrate","congratulations","congrats","festival","holiday","vacation","gift","present",
        "surprise","wish","wishes","luck","lucky","bless","blessed","peace","joy","smile","smiling","hug","kisses",
        "india","indian","mumbai","delhi","bangalore","hyderabad","chennai","kolkata","jaipur","pune","ahmedabad",
        "hindi","urdu","english","spanish","french","german","arabic","japanese","korean","italian","russian","chinese",
        "namaste","salam","shukriya","dhanyawad","bhai","yaar","dost","acha","accha","theek","thik","bahut","bohot",
        "kya","hai","nahi","nahin","haan","ha","kaise","kaisa","kaisi","kaha","kahan","abhi","aaj","kal","baad",
        "chalo","chal","milte","milna","pyar","pyaar","khush","dil","ghar","kaam","paisa","subah","raat","sham",
        "Monday","Tuesday","Wednesday","Thursday","Friday","Saturday","Sunday",
        "January","February","March","April","May","June","July","August","September","October","November","December",
        "zero","one","two","three","four","five","six","seven","eight","nine","ten","twenty","thirty","hundred","thousand",
        "person","people","child","children","baby","girl","boy","woman","women","man","men","everyone","somebody",
        "body","hand","hands","eye","eyes","face","head","hair","mind","voice","word","words","sentence","letter",
        "book","books","page","pages","note","notes","list","plan","plans","idea","ideas","story","stories","news",
        "paper","pen","pencil","table","chair","door","window","bag","clothes","shirt","shoes","watch","ring","key",
        "morning","tonight","forever","minute","minutes","hour","hours","second","seconds","moment","today","almost",
        "already","always","among","another","anyone","anything","anyway","around","arrive","became","become","before",
        "behind","better","beyond","bring","brought","cannot","certain","chance","choose","clear","close","common",
        "course","cover","current","degree","detail","direct","doctor","dollar","doubt","earlier","early","effect",
        "effort","energy","enjoy","enough","entire","except","expect","experience","explain","extra","famous","favorite",
        "figure","final","finally","forward","future","general","group","guess","happen","happened","having","history",
        "however","include","instead","interest","issue","itself","kitchen","knowledge","large","laugh","learn","learning",
        "lesson","level","local","longer","lovely","matter","maybe","meaning","member","memory","middle","might","million",
        "moment","mother","nature","nearly","necessary","normal","notice","nothing","office","often","opinion","outside",
        "parent","particular","perhaps","period","permit","personal","physical","picked","picture","player","please",
        "plenty","point","police","position","power","practice","prepare","pretty","probably","promise","public","purpose",
        "quality","quick","quite","rather","reason","recent","record","region","remain","remind","remove","repeat",
        "reply","result","return","review","school","season","second","secret","select","serious","service","several",
        "should","simple","simply","single","sister","situation","slightly","social","special","spend","spent","station",
        "strong","student","study","subject","success","sudden","suggest","summer","sunday","supply","surely","system",
        "taking","target","teacher","thank","thanks","their","things","though","thought","through","together","toward",
        "travel","trouble","trying","understand","unless","useful","usually","value","various","visit","waiting","wanted",
        "water","weather","welcome","whether","whole","window","winter","within","without","wonder","worked","worker",
        "working","would","young","yourself","myself","himself","herself","ourselves","themselves","everyone","anything",
        "everything","nothing","somewhere","anywhere","everywhere","anytime","anyone","sometimes","otherwise","meanwhile",
        "automatically","immediately","especially","successfully","definitely","absolutely","completely","beautifully",
        "wonderfully","fortunately","unfortunately","interesting","comfortable","understand","appreciate","appreciated",
        "congratulations","communication","relationship","information","application","development","experience","important",
        "different","available","impossible","necessary","tomorrow","yesterday","afternoon","remember","favorite","question",
        "keyboard","typewriter","autocorrect","suggestion","suggestions","correction","translate","dictionary","clipboard",
        "I'm","I've","I'll","I'd","don't","can't","won't","didn't","isn't","aren't","wasn't","weren't","hasn't","haven't",
        "hadn't","doesn't","shouldn't","wouldn't","couldn't","you're","you've","you'll","we're","we've","we'll","they're",
        "they've","they'll","he's","she's","it's","that's","what's","who's","there's","here's","let's","where's","how's"
    };

    private static final List<String> DICT = new ArrayList<>();
    private static final Set<String> DICT_SET = new HashSet<>();
    private static final Map<String, Integer> FREQ = new HashMap<>();

    static {
        for (int i = 0; i < DICT_WORDS.length; i++) {
            String w = DICT_WORDS[i];
            String low = w.toLowerCase(Locale.US);
            if (DICT_SET.add(low)) {
                DICT.add(w);
                FREQ.put(low, i);
            }
        }
    }

    // Direct autocorrect map for contractions, typos & common chat shorthand
    private static final Map<String, String> AUTOCORRECT = new HashMap<>();
    static {
        // Contractions
        AUTOCORRECT.put("im", "I'm");
        AUTOCORRECT.put("ive", "I've");
        AUTOCORRECT.put("id", "I'd");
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
        AUTOCORRECT.put("youre", "you're");
        AUTOCORRECT.put("youve", "you've");
        AUTOCORRECT.put("youll", "you'll");
        AUTOCORRECT.put("theyre", "they're");
        AUTOCORRECT.put("theyve", "they've");
        AUTOCORRECT.put("thats", "that's");
        AUTOCORRECT.put("whats", "what's");
        AUTOCORRECT.put("whos", "who's");
        AUTOCORRECT.put("theres", "there's");
        AUTOCORRECT.put("heres", "here's");
        AUTOCORRECT.put("lets", "let's");
        AUTOCORRECT.put("wheres", "where's");
        AUTOCORRECT.put("hows", "how's");
        AUTOCORRECT.put("shes", "she's");
        AUTOCORRECT.put("hes", "he's");
        AUTOCORRECT.put("i", "I");
        // Frequent typos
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
        AUTOCORRECT.put("recieve", "receive");
        AUTOCORRECT.put("beleive", "believe");
        AUTOCORRECT.put("acheive", "achieve");
        AUTOCORRECT.put("freind", "friend");
        AUTOCORRECT.put("frined", "friend");
        AUTOCORRECT.put("definately", "definitely");
        AUTOCORRECT.put("definatly", "definitely");
        AUTOCORRECT.put("seperate", "separate");
        AUTOCORRECT.put("occured", "occurred");
        AUTOCORRECT.put("untill", "until");
        AUTOCORRECT.put("writting", "writing");
        AUTOCORRECT.put("tomorow", "tomorrow");
        AUTOCORRECT.put("tommorow", "tomorrow");
        AUTOCORRECT.put("tmrw", "tomorrow");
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
        AUTOCORRECT.put("goood", "good");
        AUTOCORRECT.put("lvoe", "love");
        AUTOCORRECT.put("loev", "love");
        AUTOCORRECT.put("giong", "going");
        AUTOCORRECT.put("goign", "going");
        AUTOCORRECT.put("coimg", "coming");
        AUTOCORRECT.put("comign", "coming");
        AUTOCORRECT.put("realy", "really");
        AUTOCORRECT.put("rael", "real");
        AUTOCORRECT.put("awesom", "awesome");
        AUTOCORRECT.put("awsome", "awesome");
        AUTOCORRECT.put("greate", "great");
        AUTOCORRECT.put("gret", "great");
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
        AUTOCORRECT.put("wer", "were");
        AUTOCORRECT.put("wher", "where");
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
        AUTOCORRECT.put("diffrent", "different");
        AUTOCORRECT.put("importent", "important");
        AUTOCORRECT.put("availble", "available");
        AUTOCORRECT.put("necesary", "necessary");
        AUTOCORRECT.put("remmber", "remember");
        AUTOCORRECT.put("remeber", "remember");
        AUTOCORRECT.put("queston", "question");
        AUTOCORRECT.put("answr", "answer");
        AUTOCORRECT.put("problm", "problem");
        AUTOCORRECT.put("sucess", "success");
        AUTOCORRECT.put("suprise", "surprise");
        AUTOCORRECT.put("famly", "family");
        AUTOCORRECT.put("phne", "phone");
        AUTOCORRECT.put("wether", "weather");
        AUTOCORRECT.put("calender", "calendar");
        AUTOCORRECT.put("goverment", "government");
        AUTOCORRECT.put("buisness", "business");
        AUTOCORRECT.put("adress", "address");
        AUTOCORRECT.put("accomodate", "accommodate");
        AUTOCORRECT.put("completly", "completely");
        AUTOCORRECT.put("exited", "excited");
        AUTOCORRECT.put("finaly", "finally");
        AUTOCORRECT.put("happend", "happened");
        AUTOCORRECT.put("intersting", "interesting");
        AUTOCORRECT.put("knowlege", "knowledge");
        AUTOCORRECT.put("mesage", "message");
        AUTOCORRECT.put("opnion", "opinion");
        AUTOCORRECT.put("perfct", "perfect");
        AUTOCORRECT.put("posible", "possible");
        AUTOCORRECT.put("probaly", "probably");
        AUTOCORRECT.put("realise", "realize");
        AUTOCORRECT.put("somethng", "something");
        AUTOCORRECT.put("someting", "something");
        AUTOCORRECT.put("anythng", "anything");
        AUTOCORRECT.put("everythng", "everything");
        AUTOCORRECT.put("nothng", "nothing");
        AUTOCORRECT.put("tonite", "tonight");
        AUTOCORRECT.put("welcom", "welcome");
    }

    // Common bigram next-word predictions
    private static final Map<String, List<String>> NEXT = new HashMap<>();
    static {
        NEXT.put("i'm", Arrays.asList("going", "good", "sorry"));
        NEXT.put("i", Arrays.asList("am", "love", "will"));
        NEXT.put("the", Arrays.asList("best", "new", "same"));
        NEXT.put("a", Arrays.asList("lot", "good", "new"));
        NEXT.put("to", Arrays.asList("be", "do", "you"));
        NEXT.put("thank", Arrays.asList("you", "you!", "god"));
        NEXT.put("thanks", Arrays.asList("so much", "a lot", "for"));
        NEXT.put("how", Arrays.asList("are", "is", "about"));
        NEXT.put("are", Arrays.asList("you", "we", "they"));
        NEXT.put("what", Arrays.asList("is", "are", "about"));
        NEXT.put("good", Arrays.asList("morning", "night", "idea"));
        NEXT.put("happy", Arrays.asList("birthday", "to", "for"));
        NEXT.put("see", Arrays.asList("you", "ya", "soon"));
        NEXT.put("on", Arrays.asList("my", "the", "time"));
        NEXT.put("my", Arrays.asList("way", "friend", "phone"));
        NEXT.put("in", Arrays.asList("the", "my", "a"));
        NEXT.put("for", Arrays.asList("you", "the", "me"));
        NEXT.put("love", Arrays.asList("you", "this", "it"));
        NEXT.put("hello", Arrays.asList("everyone", "there!", "how"));
        NEXT.put("hey", Arrays.asList("how", "there", "what's"));
        NEXT.put("have", Arrays.asList("a", "to", "you"));
        NEXT.put("don't", Arrays.asList("know", "worry", "think"));
        NEXT.put("can", Arrays.asList("you", "we", "i"));
        NEXT.put("will", Arrays.asList("be", "you", "do"));
        NEXT.put("call", Arrays.asList("me", "you", "later"));
        NEXT.put("let's", Arrays.asList("go", "meet", "do"));
        NEXT.put("it's", Arrays.asList("a", "so", "not"));
        NEXT.put("that's", Arrays.asList("great", "good", "true"));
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

        String low = cleanToken.toLowerCase(Locale.US);
        boolean firstCap = Character.isUpperCase(cleanToken.charAt(0));
        boolean allCaps = cleanToken.length() > 1 && cleanToken.equals(cleanToken.toUpperCase(Locale.US));

        // 1. Direct autocorrect / contraction hit (highest priority!)
        String directFix = AUTOCORRECT.get(low);

        // 2. Prefix completion hits (sorted by frequency, then shorter words first)
        List<String> prefixMatches = new ArrayList<>();
        for (String w : DICT) {
            String wl = w.toLowerCase(Locale.US);
            if (wl.startsWith(low) && !wl.equals(low)) {
                prefixMatches.add(w);
            }
        }
        prefixMatches.sort((a, b) -> {
            int fa = FREQ.getOrDefault(a.toLowerCase(Locale.US), 9999);
            int fb = FREQ.getOrDefault(b.toLowerCase(Locale.US), 9999);
            return Integer.compare(fa, fb);
        });

        // 3. Fuzzy typo matches (edit distance 1 or 2 with transposition) when not an exact valid word
        boolean exactValid = DICT_SET.contains(low);
        List<String> fuzzyMatches = new ArrayList<>();
        if (!exactValid && low.length() >= 3) {
            int maxDist = low.length() <= 4 ? 1 : 2;
            List<int[]> scored = new ArrayList<>();
            for (int i = 0; i < DICT.size(); i++) {
                String wl = DICT.get(i).toLowerCase(Locale.US);
                if (Math.abs(wl.length() - low.length()) > maxDist) continue;
                int d = damerauLevenshtein(low, wl, maxDist);
                if (d > 0 && d <= maxDist) {
                    // Bonus if first letter matches
                    int bonus = (wl.charAt(0) == low.charAt(0)) ? 0 : 120;
                    int score = d * 400 + bonus + i;
                    scored.add(new int[]{score, i});
                }
            }
            scored.sort(Comparator.comparingInt(a -> a[0]));
            for (int i = 0; i < Math.min(3, scored.size()); i++) {
                fuzzyMatches.add(DICT.get(scored.get(i)[1]));
            }
        }

        // Compose 3 balanced suggestion chips: [left: verbatim or alt, center: primary fix/completion, right: next best]
        String center = null;
        String autoTarget = null;
        List<String> pool = new ArrayList<>();

        if (directFix != null) {
            center = matchCase(directFix, firstCap, allCaps, cleanToken);
            autoTarget = center;
            pool.addAll(prefixMatches);
            pool.addAll(fuzzyMatches);
        } else if (!prefixMatches.isEmpty()) {
            // Show best full-word completion in center!
            center = matchCase(prefixMatches.get(0), firstCap, allCaps, cleanToken);
            // If typed token isn't valid and prefix is super close or typo found, prefer fuzzy if user likely typoed
            if (!exactValid && !fuzzyMatches.isEmpty() && prefixMatches.get(0).length() - low.length() > 3) {
                center = matchCase(fuzzyMatches.get(0), firstCap, allCaps, cleanToken);
                autoTarget = center;
                pool.addAll(prefixMatches);
                pool.addAll(fuzzyMatches.subList(1, fuzzyMatches.size()));
            } else {
                pool.addAll(prefixMatches.subList(1, prefixMatches.size()));
                pool.addAll(fuzzyMatches);
            }
        } else if (!fuzzyMatches.isEmpty()) {
            center = matchCase(fuzzyMatches.get(0), firstCap, allCaps, cleanToken);
            autoTarget = center;
            if (fuzzyMatches.size() > 1) pool.addAll(fuzzyMatches.subList(1, fuzzyMatches.size()));
        } else {
            center = cleanToken;
        }

        // Deduplicate pool against center and cleanToken
        LinkedHashSet<String> extras = new LinkedHashSet<>();
        for (String p : pool) {
            String mc = matchCase(p, firstCap, allCaps, cleanToken);
            if (!mc.equalsIgnoreCase(center) && !mc.equals(cleanToken)) extras.add(mc);
        }
        Iterator<String> it = extras.iterator();
        String left = cleanToken.equalsIgnoreCase(center)
            ? (it.hasNext() ? it.next() : (prefixMatches.isEmpty() ? "the" : cleanToken))
            : cleanToken;
        String right = it.hasNext() ? it.next() : (exactValid ? "and" : (prefixMatches.size() > 1 ? matchCase(prefixMatches.get(1), firstCap, allCaps, cleanToken) : "the"));
        if (right.equalsIgnoreCase(center) || right.equalsIgnoreCase(left)) {
            right = it.hasNext() ? it.next() : "to";
        }

        return new Result(Arrays.asList(left, center, right), 1, autoTarget);
    }

    private static Result analyzeNonEnglish(String before, String langCode) {
        List<String> defs = MultiLangPredictions.DEFAULTS.getOrDefault(langCode, Arrays.asList("Hello", "OK", "Thanks"));
        String[] dict = MultiLangPredictions.DICTS.get(langCode);
        Map<String, String> fixes = MultiLangPredictions.FIXES.get(langCode);

        if (before == null || before.trim().isEmpty() || Character.isWhitespace(before.charAt(before.length() - 1))) {
            return new Result(defs, 1, null);
        }

        String[] parts = before.split("\\s+");
        String rawToken = parts[parts.length - 1];
        // Preserve Unicode letters & combining marks (Devanagari/Bengali/Tamil/Arabic/Cyrillic/etc.)
        String cleanToken = rawToken.replaceAll("^[^\\p{L}\\p{M}']+|[^\\p{L}\\p{M}']+$", "");
        if (cleanToken.isEmpty() || dict == null) {
            return new Result(defs, 1, null);
        }

        String low = cleanToken.toLowerCase(Locale.ROOT);
        boolean firstCap = Character.isUpperCase(cleanToken.charAt(0));
        String directFix = fixes != null ? fixes.get(low) : null;
        if (directFix != null && directFix.equalsIgnoreCase(cleanToken)) directFix = null;

        List<String> prefix = new ArrayList<>();
        for (String w : dict) {
            String wl = w.toLowerCase(Locale.ROOT);
            if (wl.startsWith(low) && !wl.equals(low)) {
                prefix.add(w);
                if (prefix.size() >= 6) break;
            }
        }

        String center = cleanToken;
        String autoTarget = null;
        List<String> extras = new ArrayList<>();
        if (directFix != null) {
            center = firstCap && Character.isLowerCase(directFix.charAt(0))
                ? Character.toUpperCase(directFix.charAt(0)) + directFix.substring(1) : directFix;
            autoTarget = center;
            extras.addAll(prefix);
        } else if (!prefix.isEmpty()) {
            String best = prefix.get(0);
            center = firstCap && Character.isLowerCase(best.charAt(0))
                ? Character.toUpperCase(best.charAt(0)) + best.substring(1) : best;
            for (int i = 1; i < prefix.size(); i++) extras.add(prefix.get(i));
        }

        String left = cleanToken.equalsIgnoreCase(center) ? defs.get(0) : cleanToken;
        String right = !extras.isEmpty() ? extras.get(0) : defs.get(Math.min(1, defs.size() - 1));
        if (right.equalsIgnoreCase(center) || right.equalsIgnoreCase(left)) {
            right = defs.get(Math.min(2, defs.size() - 1));
        }
        return new Result(Arrays.asList(left, center, right), 1, autoTarget);
    }

    private static String matchCase(String suggestion, boolean firstCap, boolean allCaps, String raw) {
        if (suggestion.equals("I") || suggestion.startsWith("I'")) return suggestion;
        if (allCaps && raw.length() > 1) return suggestion.toUpperCase(Locale.US);
        if (firstCap && !suggestion.isEmpty() && Character.isLowerCase(suggestion.charAt(0))) {
            return Character.toUpperCase(suggestion.charAt(0)) + suggestion.substring(1);
        }
        return suggestion;
    }

    // Fast bounded Optimal String Alignment (Damerau-Levenshtein) supporting adjacent swaps like teh -> the
    private static int damerauLevenshtein(String a, String b, int maxDist) {
        int m = a.length(), n = b.length();
        if (Math.abs(m - n) > maxDist) return maxDist + 1;
        int[][] dp = new int[m + 1][n + 1];
        for (int i = 0; i <= m; i++) dp[i][0] = i;
        for (int j = 0; j <= n; j++) dp[0][j] = j;
        for (int i = 1; i <= m; i++) {
            int rowMin = maxDist + 1;
            for (int j = 1; j <= n; j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                int v = Math.min(Math.min(dp[i - 1][j] + 1, dp[i][j - 1] + 1), dp[i - 1][j - 1] + cost);
                if (i > 1 && j > 1 && a.charAt(i - 1) == b.charAt(j - 2) && a.charAt(i - 2) == b.charAt(j - 1)) {
                    v = Math.min(v, dp[i - 2][j - 2] + 1);
                }
                dp[i][j] = v;
                if (v < rowMin) rowMin = v;
            }
            if (rowMin > maxDist) return maxDist + 1;
        }
        return dp[m][n];
    }
}
