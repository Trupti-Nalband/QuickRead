package com.quickread;

import org.springframework.stereotype.Service;

import java.text.BreakIterator;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Frequency-based extractive summarizer (port of text_summary.py).
 * spaCy is replaced by java.text.BreakIterator (sentences) and a regex tokenizer (words).
 */
@Service
public class TextSummarizer {

    // Same idea as spaCy's English STOP_WORDS (common subset).
    private static final Set<String> STOP_WORDS = Set.of(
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
        "with", "within", "without", "would", "yet", "you", "your", "yours", "yourself", "yourselves");

    // Words (with internal apostrophes/hyphens) or single punctuation characters, like a spaCy token stream.
    private static final Pattern TOKEN = Pattern.compile("[\\p{L}\\p{N}]+(?:['’\\-][\\p{L}\\p{N}]+)*|\\p{Punct}");

    // Python's string.punctuation check is `word.lower() in punctuation` (substring test), so
    // single punctuation chars are dropped.
    private static boolean isPunctuation(String t) {
        return t.length() == 1 && !Character.isLetterOrDigit(t.charAt(0));
    }

    public SummaryResult summarize(String rawDocs) {
        if (rawDocs == null || rawDocs.isBlank()) {
            return new SummaryResult("No text provided.", "", 0, 0);
        }

        List<String> sentences = splitSentences(rawDocs);

        // 1. Word frequencies (case-sensitive keys, like the Python version)
        Map<String, Double> wordFreq = new HashMap<>();
        for (String sentence : sentences) {
            for (String token : tokenize(sentence)) {
                String lower = token.toLowerCase(Locale.ROOT);
                if (!STOP_WORDS.contains(lower) && !isPunctuation(token)) {
                    wordFreq.merge(token, 1.0, Double::sum);
                }
            }
        }

        if (wordFreq.isEmpty()) {
            return new SummaryResult("Not enough valid words for summarization.", rawDocs, wordCount(rawDocs), 0);
        }

        // 2. Normalise by the maximum frequency
        double maxFreq = Collections.max(wordFreq.values());
        wordFreq.replaceAll((w, f) -> f / maxFreq);

        // 3. Score each sentence
        double[] scores = new double[sentences.size()];
        boolean[] scored = new boolean[sentences.size()];
        for (int i = 0; i < sentences.size(); i++) {
            for (String token : tokenize(sentences.get(i))) {
                Double f = wordFreq.get(token);
                if (f != null) {
                    scores[i] += f;
                    scored[i] = true;
                }
            }
        }

        // 4. Pick the top 30% (at least one) of the sentences
        int selectLen = Math.max(1, (int) (sentences.size() * 0.3));
        List<Integer> candidates = new ArrayList<>();
        for (int i = 0; i < sentences.size(); i++) {
            if (scored[i]) candidates.add(i);
        }
        // Highest score first; ties keep original order (heapq.nlargest is stable the same way)
        candidates.sort((a, b) -> Double.compare(scores[b], scores[a]));

        StringJoiner joiner = new StringJoiner(" ");
        for (int k = 0; k < Math.min(selectLen, candidates.size()); k++) {
            joiner.add(sentences.get(candidates.get(k)).trim());
        }
        String finalSummary = joiner.toString();

        return new SummaryResult(finalSummary, rawDocs, wordCount(rawDocs), wordCount(finalSummary));
    }

    private static int wordCount(String s) {
        String t = s.trim();
        return t.isEmpty() ? 0 : t.split("\\s+").length;
    }

    private static List<String> tokenize(String text) {
        List<String> tokens = new ArrayList<>();
        Matcher m = TOKEN.matcher(text);
        while (m.find()) tokens.add(m.group());
        return tokens;
    }

    private static List<String> splitSentences(String text) {
        List<String> out = new ArrayList<>();
        BreakIterator it = BreakIterator.getSentenceInstance(Locale.ENGLISH);
        it.setText(text);
        int start = it.first();
        for (int end = it.next(); end != BreakIterator.DONE; start = end, end = it.next()) {
            String s = text.substring(start, end).trim();
            if (!s.isEmpty()) out.add(s);
        }
        return out;
    }
}
