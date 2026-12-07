package com.quickread;

import java.util.List;

/**
 * Result of a summarisation run.
 *
 * @param summary             the extracted summary (sentences kept in original order)
 * @param originalText        the cleaned input text
 * @param originalWordCount   words in the input
 * @param summaryWordCount    words in the summary
 * @param keywords            most important keywords, strongest first
 * @param sentenceCount       sentences found in the input
 * @param summarySentenceCount sentences kept in the summary
 * @param reductionPercent    how much shorter the summary is (0-100)
 * @param minutesSaved        estimated reading time saved, in minutes (200 wpm)
 */
public record SummaryResult(String summary,
                            String originalText,
                            int originalWordCount,
                            int summaryWordCount,
                            List<String> keywords,
                            int sentenceCount,
                            int summarySentenceCount,
                            int reductionPercent,
                            double minutesSaved) {

    public static SummaryResult message(String message, String original, int originalWords) {
        return new SummaryResult(message, original, originalWords, 0, List.of(), 0, 0, 0, 0);
    }
}
