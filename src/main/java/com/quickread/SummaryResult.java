package com.quickread;

/** Replaces the 4-tuple returned by Python's summarizer(). */
public record SummaryResult(String summary, String originalText, int originalWordCount, int summaryWordCount) {
}
