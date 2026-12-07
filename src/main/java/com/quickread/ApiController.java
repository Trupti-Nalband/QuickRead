package com.quickread;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * JSON API so the summarizer can be used from other apps:
 *   POST /api/summarize   {"text": "...", "ratio": 30}
 */
@RestController
@RequestMapping("/api")
public class ApiController {

    public record SummarizeRequest(String text, Integer ratio) {
    }

    private final TextSummarizer summarizer;

    public ApiController(TextSummarizer summarizer) {
        this.summarizer = summarizer;
    }

    @PostMapping("/summarize")
    public SummaryResult summarize(@RequestBody SummarizeRequest req) {
        if (req == null || req.text() == null || req.text().isBlank()) {
            throw new InvalidInputException("Field 'text' is required.");
        }
        if (req.text().length() > SummaryController.MAX_CHARS) {
            throw new InvalidInputException("Text is too long.");
        }
        int percent = req.ratio() == null ? 30 : req.ratio();
        return summarizer.summarize(req.text(), Math.min(60, Math.max(10, percent)) / 100.0);
    }

    /** Local handler wins over the HTML one in GlobalExceptionHandler, so API clients get JSON. */
    @ExceptionHandler(InvalidInputException.class)
    public ResponseEntity<Map<String, String>> invalid(InvalidInputException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", e.getMessage()));
    }
}
