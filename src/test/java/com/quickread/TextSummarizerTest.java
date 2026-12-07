package com.quickread;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TextSummarizerTest {
    private final TextSummarizer s = new TextSummarizer();

    @Test
    void emptyInput() {
        SummaryResult r = s.summarize("   ");
        assertEquals("No text provided.", r.summary());
        assertEquals(0, r.originalWordCount());
    }

    @Test
    void onlyStopwords() {
        assertEquals("Not enough valid words for summarization.", s.summarize("the and of .").summary());
    }

    @Test
    void picksAtLeastOneSentence() {
        SummaryResult r = s.summarize("Java is great. Java runs on the JVM. Cats purr. Java is portable.");
        assertFalse(r.summary().isBlank());
        assertTrue(r.summaryWordCount() < r.originalWordCount());
    }
}
