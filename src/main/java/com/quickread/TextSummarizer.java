package com.quickread;

import org.springframework.stereotype.Service;

import java.text.BreakIterator;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Frequency-based extractive summarizer.
 *
 * Improvements over the original Python version:
 *  - case-insensitive counting ("Java" and "java" are the same word) plus light stemming
 *  - sentence scores are length-normalised, so long sentences do not win automatically
 *  - first sentence gets a small boost (usually states the topic)
 *  - near-duplicate sentences are skipped
 *  - the summary keeps the original sentence order (the old version returned score order)
 *  - the summary ratio is configurable
 *  - keywords and statistics are returned for the UI
 */
@Service
public class TextSummarizer {

    public static final double DEFAULT_RATIO = 0.30;
    public static final double MIN_RATIO = 0.10;
    public static final double MAX_RATIO = 0.60;
    private static final double DUPLICATE_THRESHOLD = 0.60;
    private static final int KEYWORD_COUNT = 6;
    private static final int WORDS_PER_MINUTE = 200;

    private static final Set<String> STOP_WORDS = new HashSet<>(Arrays.asList(
        "a", "about", "above", "after", "again", "against", "all", "almost", "also", "although",
        "always", "am", "among", "an", "and", "another", "any", "anyone", "anything", "are", "around",
        "as", "at", "back", "be", "became", "because", "become", "becomes", "been", "before", "behind",
        "being", "below", "between", "both", "but", "by", "can", "cannot", "could", "did", "do", "does",
        "doing", "done", "down", "during", "each", "either", "else", "elsewhere", "enough", "even",
        "ever", "every", "everyone", "everything", "few", "first", "for", "former", "from", "further",
        "had", "has", "have", "having", "he", "her", "here", "hers", "herself", "him", "himself", "his",
        "how", "however", "i", "if", "in", "into", "is", "it", "its", "itself", "just", "keep", "last",
        "latter", "least", "less", "made", "make", "many", "may", "me", "might", "more", "moreover",
        "most", "mostly", "much", "must", "my", "myself", "neither", "never", "next", "no", "nobody",
        "none", "nor", "not", "nothing", "now", "nowhere", "of", "off", "often", "on", "once", "one",
        "only", "onto", "or", "other", "others", "otherwise", "our", "ours", "ourselves", "out", "over",
        "own", "per", "perhaps", "rather", "same", "say", "see", "seem", "seemed", "seems", "several",
        "she", "should", "since", "so", "some", "somehow", "someone", "something", "sometimes", "still",
        "such", "take", "than", "that", "the", "their", "theirs", "them", "themselves", "then", "there",
        "therefore", "these", "they", "this", "those", "though", "through", "throughout", "thus", "to",
        "together", "too", "toward", "towards", "under", "until", "up", "upon", "us", "used", "using",
        "various", "very", "via", "was", "we", "well", "were", "what", "whatever", "when", "whenever",
        "where", "whether", "which", "while", "who", "whoever", "whole", "whom", "whose", "why", "will",
        "with", "within", "without", "would", "across", "along", "able", "like", "get", "got", "new", "yet", "you", "your", "yours", "yourself", "yourselves",
        "don't", "doesn't", "didn't", "isn't", "wasn't", "it's", "that's", "there's", "can't", "won't"));

    /** Sentence enders that are really abbreviations - BreakIterator may split after them. */
    private static final Set<String> ABBREVIATIONS = Set.of(
        "dr.", "mr.", "mrs.", "ms.", "prof.", "sr.", "jr.", "st.", "vs.", "etc.", "e.g.", "i.e.",
        "fig.", "no.", "approx.", "inc.", "ltd.", "co.", "u.s.", "u.k.");

    private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{N}]+(?:['’][\\p{L}]+)?");

    /* ---------------------------------------------------------------- public API */

    public SummaryResult summarize(String rawDocs) {
        return summarize(rawDocs, DEFAULT_RATIO);
    }

    public SummaryResult summarize(String rawDocs, double ratio) {
        String text = clean(rawDocs);
        if (text.isEmpty()) {
            return SummaryResult.message("No text provided.", "", 0);
        }
        ratio = Math.min(MAX_RATIO, Math.max(MIN_RATIO, ratio));

        List<String> sentences = splitSentences(text);
        int totalWords = wordCount(text);

        // Pre-tokenise every sentence once: list of {stem} content words.
        List<List<String>> stems = new ArrayList<>();
        Map<String, Integer> freq = new HashMap<>();
        Map<String, Map<String, Integer>> surfaceForms = new HashMap<>();   // stem -> (word -> count)
        for (String sentence : sentences) {
            List<String> sentenceStems = new ArrayList<>();
            Matcher m = WORD.matcher(sentence);
            while (m.find()) {
                String word = m.group().toLowerCase(Locale.ROOT);
                if (STOP_WORDS.contains(word) || word.length() < 2 || isNumber(word)) continue;
                String stem = stem(word);
                if (STOP_WORDS.contains(stem)) continue;              // e.g. "makes" -> "make"
                sentenceStems.add(stem);
                freq.merge(stem, 1, Integer::sum);
                surfaceForms.computeIfAbsent(stem, k -> new HashMap<>()).merge(word, 1, Integer::sum);
            }
            stems.add(sentenceStems);
        }

        if (freq.isEmpty()) {
            return SummaryResult.message("Not enough valid words for summarization.", text, totalWords);
        }

        // Normalise by the maximum frequency
        double maxFreq = Collections.max(freq.values());
        Map<String, Double> weight = new HashMap<>();
        freq.forEach((w, c) -> weight.put(w, c / maxFreq));

        // Very short input: nothing to cut, return it as is.
        if (sentences.size() <= 2) {
            return build(text, text, sentences.size(), sentences.size(), totalWords, topKeywords(freq, surfaceForms));
        }

        // Score sentences
        int n = sentences.size();
        double[] score = new double[n];
        for (int i = 0; i < n; i++) {
            List<String> st = stems.get(i);
            if (st.size() < 3) continue;                       // fragments / headings are never picked
            double sum = 0;
            for (String s : st) sum += weight.getOrDefault(s, 0.0);
            score[i] = sum / Math.sqrt(st.size());             // reward density, not just length
            if (i == 0) score[i] *= 1.25;                      // lead sentence usually states the topic
        }

        int target = Math.max(1, (int) Math.round(n * ratio));

        // Rank candidates, best first (ties keep document order)
        List<Integer> ranked = new ArrayList<>();
        for (int i = 0; i < n; i++) if (score[i] > 0) ranked.add(i);
        ranked.sort((a, b) -> Double.compare(score[b], score[a]));

        // Greedy pick that skips near-duplicates of what is already chosen
        List<Integer> picked = new ArrayList<>();
        for (int idx : ranked) {
            if (picked.size() >= target) break;
            if (isRedundant(stems.get(idx), picked, stems)) continue;
            picked.add(idx);
        }
        if (picked.isEmpty()) {
            return SummaryResult.message("Not enough valid words for summarization.", text, totalWords);
        }

        Collections.sort(picked);                              // restore original order
        StringJoiner joiner = new StringJoiner(" ");
        for (int idx : picked) joiner.add(sentences.get(idx));

        return build(joiner.toString(), text, n, picked.size(), totalWords, topKeywords(freq, surfaceForms));
    }

    /** Cleans raw text (also used for PDF output): joins hyphenated line breaks and collapses whitespace. */
    public static String clean(String raw) {
        if (raw == null) return "";
        String t = raw.replace("\r\n", "\n").replace('\r', '\n').replace('\u00A0', ' ');
        t = t.replaceAll("(\\p{L})-\\n(\\p{L})", "$1$2");     // "summa-\nrization" -> "summarization"
        t = t.replaceAll("\\n{2,}", "\u0001");                       // mark paragraph breaks
        t = t.replace('\n', ' ');                                    // single line breaks inside a sentence
        t = t.replaceAll("([.!?])\\s*\u0001", "$1 ");              // paragraph already ends with punctuation
        t = t.replace("\u0001", ". ");                              // otherwise a paragraph break ends a sentence
        t = t.replaceAll("[ \\t\\x0B\\f]+", " ");
        return t.trim();
    }

    /* ---------------------------------------------------------------- helpers */

    private SummaryResult build(String summary, String original, int sentenceCount, int summarySentences,
                                int originalWords, List<String> keywords) {
        int summaryWords = wordCount(summary);
        int reduction = originalWords == 0 ? 0
                : (int) Math.round(100.0 * (originalWords - summaryWords) / originalWords);
        double minutes = Math.max(0, originalWords - summaryWords) / (double) WORDS_PER_MINUTE;
        minutes = Math.round(minutes * 10.0) / 10.0;
        return new SummaryResult(summary, original, originalWords, summaryWords, keywords,
                sentenceCount, summarySentences, reduction, minutes);
    }

    private static boolean isRedundant(List<String> candidate, List<Integer> picked, List<List<String>> stems) {
        Set<String> a = new HashSet<>(candidate);
        if (a.isEmpty()) return true;
        for (int p : picked) {
            Set<String> b = new HashSet<>(stems.get(p));
            Set<String> inter = new HashSet<>(a);
            inter.retainAll(b);
            Set<String> union = new HashSet<>(a);
            union.addAll(b);
            if (union.isEmpty()) continue;
            double jaccard = (double) inter.size() / union.size();
            double overlap = (double) inter.size() / Math.min(a.size(), b.size());   // one sentence inside the other
            if (jaccard >= DUPLICATE_THRESHOLD || (Math.min(a.size(), b.size()) >= 4 && overlap >= 0.8)) return true;
        }
        return false;
    }

    private static List<String> topKeywords(Map<String, Integer> freq, Map<String, Map<String, Integer>> forms) {
        return freq.entrySet().stream()
                .sorted((x, y) -> y.getValue() != x.getValue().intValue()
                        ? Integer.compare(y.getValue(), x.getValue())
                        : x.getKey().compareTo(y.getKey()))
                .limit(KEYWORD_COUNT)
                .map(e -> forms.get(e.getKey()).entrySet().stream()
                        .max(Map.Entry.comparingByValue()).get().getKey())   // most common real word for the stem
                .toList();
    }

    /** Very light suffix stripper: enough to merge "summaries/summary", "summarizing/summarize". */
    static String stem(String w) {
        if (w.length() > 4 && w.endsWith("ies")) return w.substring(0, w.length() - 3) + "y";
        if (w.length() > 5 && w.endsWith("ing")) {
            String s = w.substring(0, w.length() - 3);
            return s.endsWith("e") ? s.substring(0, s.length() - 1) : undouble(s);
        }
        if (w.length() > 4 && w.endsWith("ed")) {
            String s = w.substring(0, w.length() - 2);
            return s.endsWith("e") ? s.substring(0, s.length() - 1) : undouble(s);
        }
        if (w.length() > 3 && w.endsWith("es") && (w.endsWith("ses") || w.endsWith("xes") || w.endsWith("ches")
                || w.endsWith("shes"))) return w.substring(0, w.length() - 2);
        if (w.length() > 3 && w.endsWith("s") && !w.endsWith("ss") && !w.endsWith("us") && !w.endsWith("is"))
            return w.substring(0, w.length() - 1);
        if (w.length() > 3 && w.endsWith("e")) return w.substring(0, w.length() - 1);
        return w;
    }

    private static String undouble(String s) {
        int l = s.length();
        return l > 2 && s.charAt(l - 1) == s.charAt(l - 2) && "bdgmnprt".indexOf(s.charAt(l - 1)) >= 0
                ? s.substring(0, l - 1) : s;
    }

    private static boolean isNumber(String w) {
        for (int i = 0; i < w.length(); i++) if (!Character.isDigit(w.charAt(i))) return false;
        return true;
    }

    static int wordCount(String s) {
        String t = s.trim();
        return t.isEmpty() ? 0 : t.split("\\s+").length;
    }

    static List<String> splitSentences(String text) {
        List<String> raw = new ArrayList<>();
        BreakIterator it = BreakIterator.getSentenceInstance(Locale.ENGLISH);
        it.setText(text);
        int start = it.first();
        for (int end = it.next(); end != BreakIterator.DONE; start = end, end = it.next()) {
            String s = text.substring(start, end).trim();
            if (!s.isEmpty()) raw.add(s);
        }
        // Merge pieces that were split after an abbreviation such as "Dr." or "e.g."
        List<String> out = new ArrayList<>();
        StringBuilder carry = new StringBuilder();
        for (String s : raw) {
            if (carry.length() > 0) carry.append(' ');
            carry.append(s);
            String lastToken = lastToken(s).toLowerCase(Locale.ROOT);
            if (!ABBREVIATIONS.contains(lastToken)) {
                out.add(carry.toString());
                carry.setLength(0);
            }
        }
        if (carry.length() > 0) out.add(carry.toString());
        return out;
    }

    private static String lastToken(String s) {
        int i = s.lastIndexOf(' ');
        return i < 0 ? s : s.substring(i + 1);
    }
}
