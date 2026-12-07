# QuickRead (Java / Spring Boot)

Java port of the Flask "march2025" text/PDF summarizer, with bug fixes and a better summarizer.

## Run
Requires JDK 17+ and Maven.

    mvn spring-boot:run
    # open http://localhost:8080
    mvn test            # unit tests for the summarizer

## JSON API

    curl -X POST localhost:8080/api/summarize \
         -H "Content-Type: application/json" \
         -d '{"text": "Your long text...", "ratio": 30}'

`ratio` is the percentage of sentences to keep (10-60, default 30).

## Mapping from the Python project
| Python                    | Java                                         |
|---------------------------|----------------------------------------------|
| `app.py` (Flask)          | `SummaryController`, `ApiController`         |
| `text_summary.py` (spaCy) | `TextSummarizer`, `SummaryResult`            |
| PyPDF2                    | Apache PDFBox 3                              |
| Jinja2 templates          | Thymeleaf (`src/main/resources/templates`)   |

## Logic improvements
- Word counting is case-insensitive with light stemming (Java/java, summary/summaries).
- Sentence score is length-normalised; the lead sentence gets a small boost.
- Near-duplicate sentences are skipped.
- Summary keeps the original sentence order (the Python version returned score order).
- Summary length selectable in the UI (15 / 30 / 45 %).
- Abbreviations (Dr., e.g., etc.) no longer split sentences.
- PDF text is cleaned (hyphenated line breaks joined, paragraph breaks kept as sentence ends).
- Result page shows reduction %, sentences kept, reading time saved, key topics, and Copy/Download buttons.

## Bugs fixed
- Python: `rawtext = text` was inside the page loop; spaCy model reloaded on every request.
- Python: word frequency was case-sensitive; `.PDF` uploads were rejected.
- Errors (empty text, non-PDF, encrypted/corrupt/scanned PDF, oversize file) now show a friendly page instead of a bare string or stack trace.
- JS: three competing `window.onload` handlers merged into one; `goToDashboard` set its flag after navigating; footer called an undefined `goToHome()`; unclosed `dashboard-page` div; "Download" included the heading text.
- Passwords are SHA-256 hashed in localStorage instead of stored in plain text.
- `about`/`privacy` pages linked a stylesheet that did not exist.

## Limits / notes
- Login/register is still a client-side demo and does not protect the server endpoints. Use Spring Security if you need real authentication.
- Input limit: 300,000 characters, 300 PDF pages, 20 MB upload.
- Scanned (image-only) PDFs need OCR and are rejected with a clear message.
