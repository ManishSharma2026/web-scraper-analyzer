package scraper.export;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import scraper.model.PageData;
import scraper.util.AppLogger;

import java.io.*;
import java.nio.file.*;
import java.util.List;
import java.util.Map;

/**
 * Exports the full analysis report to a pretty-printed JSON file.
 */
public class JsonExporter {

    private static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .serializeNulls()
            .create();

    public void export(Map<String, Object> report, String outputDir) {
        try {
            Path dir  = Files.createDirectories(Path.of(outputDir));
            Path file = dir.resolve("report.json");
            Files.writeString(file, GSON.toJson(report));
            AppLogger.info("JSON report written → " + file.toAbsolutePath());
        } catch (IOException e) {
            AppLogger.warn("JSON export failed: " + e.getMessage());
        }
    }
}
