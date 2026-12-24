package com.typewriter.keyboard;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class PredictionEngine {
    private static final String[] WORDS = {
        "I'm", "I", "The", "the", "you", "your", "that", "this", "have", "with", "what", "how",
        "are", "good", "morning", "night", "thank", "thanks", "please", "sorry", "hello", "hey",
        "love", "really", "great", "awesome", "happy", "today", "tomorrow", "time", "where", "when",
        "would", "could", "should", "just", "going", "coming", "there", "here", "want", "need",
        "make", "like", "typewriter", "keyboard", "theme", "emoji", "clipboard", "translate",
        "friend", "family", "home", "work", "call", "message", "soon", "later", "best", "cool",
        "nice", "very", "much", "always", "never", "maybe", "sure", "yes", "yeah", "wait",
        "meet", "dinner", "coffee", "music", "photo", "beautiful", "because", "about",
        "know", "think", "right", "still", "will", "from", "been", "done", "send", "okay", "bro"
    };

    private static final Map<String, List<String>> NEXT = new HashMap<>();
    static {
        NEXT.put("i'm", Arrays.asList("going", "so", "good"));
        NEXT.put("i", Arrays.asList("am", "love", "will"));
        NEXT.put("the", Arrays.asList("best", "new", "way"));
        NEXT.put("thank", Arrays.asList("you", "you!", "god"));
        NEXT.put("thanks", Arrays.asList("so much", "a lot", "bro"));
        NEXT.put("how", Arrays.asList("are", "is", "about"));
        NEXT.put("are", Arrays.asList("you", "we", "they"));
        NEXT.put("good", Arrays.asList("morning", "night", "idea"));
        NEXT.put("see", Arrays.asList("you", "ya", "soon"));
        NEXT.put("on", Arrays.asList("my", "the", "time"));
        NEXT.put("my", Arrays.asList("way", "friend", "phone"));
        NEXT.put("love", Arrays.asList("this", "you", "it"));
        NEXT.put("what", Arrays.asList("is", "are", "do"));
        NEXT.put("hello", Arrays.asList("everyone", "there!", "friend"));
        NEXT.put("hey", Arrays.asList("how", "there", "bro"));
    }

    public static List<String> suggest(String before) {
        if (before == null || before.trim().isEmpty()) {
            return Arrays.asList("I'm", "I", "The");
        }
        char lastCh = before.charAt(before.length() - 1);
        if (Character.isWhitespace(lastCh)) {
            String trimmed = before.trim();
            String[] parts = trimmed.split("\\s+");
            String lw = parts[parts.length - 1].toLowerCase().replaceAll("[^a-z']", "");
            List<String> hit = NEXT.get(lw);
            return hit != null ? hit : Arrays.asList("the", "to", "and");
        } else {
            String[] parts = before.split("\\s+");
            String prefix = parts[parts.length - 1].toLowerCase().replaceAll("[^a-z']", "");
            if (prefix.isEmpty()) return Arrays.asList("I'm", "I", "The");
            List<String> m = new ArrayList<>();
            for (String w : WORDS) {
                String wl = w.toLowerCase();
                if (wl.startsWith(prefix) && !wl.equals(prefix)) m.add(w);
            }
            return Arrays.asList(
                prefix.equals("i") ? "I" : (!m.isEmpty() ? m.get(0) : prefix),
                m.size() > 1 ? m.get(1) : "the",
                m.size() > 2 ? m.get(2) : "you"
            );
        }
    }
}
