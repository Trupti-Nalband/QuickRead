package com.quickread;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TextSummarizerTest {

    private static final String SAMPLE =
        "Java is a popular programming language. Java runs on a virtual machine called the JVM. "
      + "Many companies use java for large backend systems. Python is also popular for data science. "
      + "The JVM makes Java portable across platforms. Cats are nice animals. Java developers value stability. "
      + "Dr. Smith said the JVM makes Java portable across many platforms. Summaries help busy readers. "
      + "Summarizing text saves time.";

    private final TextSummarizer s = new TextSummarizer();

    @Test
    void emptyInput() {
        SummaryResult r = s.summarize("   ");
        assertEquals("No text provided.", r.summary());
        assertEquals(0, r.originalWordCount());
    }

    @Test
    void nullInput() {
        assertEquals("No text provided.", s.summarize(null).summary());
    }

    @Test
    void onlyStopwords() {
        assertEquals("Not enough valid words for summarization.", s.summarize("the and of .").summary());
    }

    @Test
    void shortInputIsReturnedUnchanged() {
        SummaryResult r = s.summarize("One short sentence about cats.");
        assertEquals("One short sentence about cats.", r.summary());
        assertEquals(0, r.reductionPercent());
    }

    @Test
    void summaryIsShorterAndNeverEmpty() {
        SummaryResult r = s.summarize(SAMPLE);
        assertFalse(r.summary().isBlank());
        assertTrue(r.summaryWordCount() < r.originalWordCount());
        assertTrue(r.reductionPercent() > 0);
    }

    @Test
    void higherRatioGivesLongerSummary() {
        int shortLen = s.summarize(SAMPLE, 0.10).summaryWordCount();
        int longLen = s.summarize(SAMPLE, 0.60).summaryWordCount();
        assertTrue(longLen > shortLen);
    }

    @Test
    void ratioIsClamped() {
        // absurd ratios must not throw or return the whole text
        assertDoesNotThrow(() -> s.summarize(SAMPLE, 5.0));
        assertTrue(s.summarize(SAMPLE, 5.0).summaryWordCount() < s.summarize(SAMPLE).originalWordCount());
        assertDoesNotThrow(() -> s.summarize(SAMPLE, -1));
    }

    @Test
    void sentencesKeepOriginalOrder() {
        String summary = s.summarize(SAMPLE, 0.6).summary();
        int a = SAMPLE.indexOf("Java is a popular");
        int b = SAMPLE.indexOf("The JVM makes Java portable across platforms.");
        assertTrue(summary.indexOf("Java is a popular") < summary.indexOf("The JVM makes Java portable across platforms."));
        assertTrue(a < b);
    }

    @Test
    void wordCountsAreCaseInsensitive() {
        // "Java"/"java" must count as one word, so it should be the top keyword
        assertEquals("java", s.summarize(SAMPLE).keywords().get(0));
    }

    @Test
    void keywordsExcludeStopwords() {
        List<String> keywords = s.summarize(SAMPLE).keywords();
        assertFalse(keywords.contains("across"));
        assertFalse(keywords.contains("the"));
    }

    @Test
    void abbreviationsDoNotSplitSentences() {
        assertEquals(2, TextSummarizer.splitSentences("Dr. Smith went home. He slept.").size());
    }

    @Test
    void cleanJoinsHyphenatedLineBreaksAndParagraphs() {
        assertEquals("The summarization works. It joins lines. New paragraph here.",
                TextSummarizer.clean("The summa-\nrization works.\nIt joins lines\n\nNew paragraph here."));
    }

    @Test
    void stemmerMergesWordForms() {
        assertEquals(TextSummarizer.stem("summaries"), TextSummarizer.stem("summary"));
        assertEquals(TextSummarizer.stem("summarizing"), TextSummarizer.stem("summarize"));
        assertEquals(TextSummarizer.stem("platforms"), TextSummarizer.stem("platform"));
    }
}
