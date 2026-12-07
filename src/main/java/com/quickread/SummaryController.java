package com.quickread;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;

@Controller
public class SummaryController {

    private final TextSummarizer summarizer;

    public SummaryController(TextSummarizer summarizer) {
        this.summarizer = summarizer;
    }

    @GetMapping("/")
    public String index() {
        return "index";
    }

    @PostMapping("/analyze")
    public String analyze(@RequestParam("rawtext") String rawText, Model model) {
        return renderSummary(summarizer.summarize(rawText), model);
    }

    @PostMapping("/analyze_pdf")
    public Object analyzePdf(@RequestParam(value = "pdf_file", required = false) MultipartFile pdfFile,
                             Model model) throws IOException {
        String name = pdfFile == null ? null : pdfFile.getOriginalFilename();
        if (pdfFile == null || pdfFile.isEmpty() || name == null || !name.toLowerCase().endsWith(".pdf")) {
            return ResponseEntity.ok("Please upload a valid PDF file.");
        }

        StringBuilder text = new StringBuilder();
        try (InputStream in = pdfFile.getInputStream();
             PDDocument doc = Loader.loadPDF(in.readAllBytes())) {
            text.append(new PDFTextStripper().getText(doc));
        }
        return renderSummary(summarizer.summarize(text.toString()), model);
    }

    @GetMapping("/privacy")
    public String privacy() {
        return "privacy";
    }

    @GetMapping("/about")
    public String about() {
        return "about";
    }

    private String renderSummary(SummaryResult r, Model model) {
        model.addAttribute("summary", r.summary());
        model.addAttribute("original_text", r.originalText());
        model.addAttribute("len_orig_text", r.originalWordCount());
        model.addAttribute("len_summary", r.summaryWordCount());
        return "summary";
    }
}
