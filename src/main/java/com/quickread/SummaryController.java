package com.quickread;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;

@Controller
public class SummaryController {

    /** Hard limit on input size so a huge paste cannot freeze the server. */
    static final int MAX_CHARS = 300_000;
    static final int MAX_PDF_PAGES = 300;

    private final TextSummarizer summarizer;

    public SummaryController(TextSummarizer summarizer) {
        this.summarizer = summarizer;
    }

    @GetMapping("/")
    public String index() {
        return "index";
    }

    @PostMapping("/analyze")
    public String analyze(@RequestParam("rawtext") String rawText,
                          @RequestParam(value = "ratio", defaultValue = "30") int ratioPercent,
                          Model model) {
        if (rawText == null || rawText.isBlank()) {
            throw new InvalidInputException("Please enter some text to summarize.");
        }
        if (rawText.length() > MAX_CHARS) {
            throw new InvalidInputException("Text is too long. Please keep it under " + MAX_CHARS + " characters.");
        }
        return render(summarizer.summarize(rawText, toRatio(ratioPercent)), model);
    }

    @PostMapping("/analyze_pdf")
    public String analyzePdf(@RequestParam(value = "pdf_file", required = false) MultipartFile pdfFile,
                             @RequestParam(value = "ratio", defaultValue = "30") int ratioPercent,
                             Model model) throws IOException {
        if (pdfFile == null || pdfFile.isEmpty()) {
            throw new InvalidInputException("Please choose a PDF file to upload.");
        }
        String name = pdfFile.getOriginalFilename() == null ? "" : pdfFile.getOriginalFilename().toLowerCase(Locale.ROOT);
        if (!name.endsWith(".pdf")) {
            throw new InvalidInputException("Please upload a valid PDF file.");
        }

        String text;
        try (InputStream in = pdfFile.getInputStream();
             PDDocument doc = Loader.loadPDF(in.readAllBytes())) {
            if (doc.isEncrypted()) {
                throw new InvalidInputException("This PDF is password protected and cannot be read.");
            }
            if (doc.getNumberOfPages() > MAX_PDF_PAGES) {
                throw new InvalidInputException("PDF has too many pages (limit " + MAX_PDF_PAGES + ").");
            }
            text = new PDFTextStripper().getText(doc);
        }

        if (text == null || text.isBlank()) {
            throw new InvalidInputException(
                "No readable text found in this PDF. It may be a scanned document made of images.");
        }
        if (text.length() > MAX_CHARS) {
            text = text.substring(0, MAX_CHARS);   // summarise the first part rather than failing
        }
        return render(summarizer.summarize(text, toRatio(ratioPercent)), model);
    }

    @GetMapping("/privacy")
    public String privacy() {
        return "privacy";
    }

    @GetMapping("/about")
    public String about() {
        return "about";
    }

    private static double toRatio(int percent) {
        return Math.min(60, Math.max(10, percent)) / 100.0;
    }

    private String render(SummaryResult r, Model model) {
        model.addAttribute("result", r);
        model.addAttribute("summary", r.summary());
        model.addAttribute("original_text", r.originalText());
        model.addAttribute("len_orig_text", r.originalWordCount());
        model.addAttribute("len_summary", r.summaryWordCount());
        return "summary";
    }
}
