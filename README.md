# QuickRead (Java / Spring Boot)

Java port of the Flask "march2025" text/PDF summarizer.

| Python                      | Java                                              |
|-----------------------------|---------------------------------------------------|
| Flask `app.py`              | `SummaryController` (Spring MVC)                  |
| `text_summary.summarizer`   | `TextSummarizer` + `SummaryResult` record         |
| spaCy sentences/tokens      | `java.text.BreakIterator` + regex tokenizer       |
| PyPDF2                      | Apache PDFBox 3                                   |
| Jinja2 templates            | Thymeleaf (`src/main/resources/templates`)        |
| `static/`                   | `src/main/resources/static`                       |

## Run
Requires JDK 17+ and Maven.

    mvn spring-boot:run
    # open http://localhost:8080

## Notes
- Login/register is client-side only (localStorage), unchanged from the original.
- Summaries differ slightly from spaCy output because tokenization/sentence splitting is not identical.
