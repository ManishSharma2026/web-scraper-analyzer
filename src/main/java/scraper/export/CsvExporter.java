package scraper.export;

import scraper.model.PageData;
import scraper.util.AppLogger;

import java.io.*;
import java.nio.file.*;
import java.util.List;

/**
 * Exports the raw {@link PageData} rows to a CSV file suitable for
 * import into Excel, pandas, or a database.
 */
public class CsvExporter {

    private static final String HEADER =
            "url,title,status_code,depth,word_count,outbound_links,fetch_ms,fetched_at";

    public void export(List<PageData> pages, String outputDir) {
        try {
            Path dir  = Files.createDirectories(Path.of(outputDir));
            Path file = dir.resolve("pages.csv");

            try (var writer = Files.newBufferedWriter(file)) {
                writer.write(HEADER);
                writer.newLine();
                for (PageData p : pages) {
                    writer.write(csvRow(p));
                    writer.newLine();
                }
            }
            AppLogger.info("CSV export written → " + file.toAbsolutePath());
        } catch (IOException e) {
            AppLogger.warn("CSV export failed: " + e.getMessage());
        }
    }

    private String csvRow(PageData p) {
        return String.join(",",
                escape(p.url()),
                escape(p.title()),
                String.valueOf(p.statusCode()),
                String.valueOf(p.depth()),
                String.valueOf(p.wordCount()),
                String.valueOf(p.outboundLinks().size()),
                String.valueOf(p.fetchDurationMs()),
                p.fetchedAt().toString()
        );
    }

    private String escape(String value) {
        if (value == null) return "";
        // Wrap in quotes and escape internal quotes per RFC 4180
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }
}
