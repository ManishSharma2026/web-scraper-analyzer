package scraper;

import scraper.analyzer.AnalysisPipeline;
import scraper.config.ScraperConfig;
import scraper.core.WebCrawler;
import scraper.export.CsvExporter;
import scraper.export.JsonExporter;
import scraper.model.PageData;
import scraper.util.AppLogger;

import java.util.List;
import java.util.Map;

/**
 * ╔══════════════════════════════════════════════════════════════╗
 * ║          WebScraper + Data Analyzer — Portfolio Project      ║
 * ╚══════════════════════════════════════════════════════════════╝
 *
 * Usage:
 *   java -jar web-scraper-analyzer.jar <seedUrl> [options]
 *
 * Options:
 *   --depth  <n>   Max crawl depth            (default: 3)
 *   --pages  <n>   Max pages to scrape        (default: 100)
 *   --delay  <ms>  Request delay in ms        (default: 500)
 *   --threads <n>  Thread pool size           (default: CPU cores)
 *   --domain <d>   Restrict crawl to domain   (default: any)
 *   --out   <dir>  Output directory           (default: output)
 *   --no-robots    Ignore robots.txt
 *
 * Example:
 *   java -jar web-scraper-analyzer.jar https://example.com --depth 2 --pages 50
 */
public class Main {

    public static void main(String[] args) {
        if (args.length == 0) {
            printUsage();
            System.exit(1);
        }

        ScraperConfig config = parseArgs(args);

        // ── 1. Crawl ───────────────────────────────────────────────────────────
        WebCrawler crawler = new WebCrawler(config);
        List<PageData> pages = crawler.crawl();

        if (pages.isEmpty()) {
            AppLogger.error("No pages were collected. Check the seed URL and your network.");
            System.exit(1);
        }

        // ── 2. Analyse ────────────────────────────────────────────────────────
        AppLogger.info("Running analysis pipeline on " + pages.size() + " pages...");
        Map<String, Object> report = AnalysisPipeline.defaultPipeline().run(pages);

        // ── 3. Print summary to console ───────────────────────────────────────
        printSummary(report, pages);

        // ── 4. Export ─────────────────────────────────────────────────────────
        if (config.isExportJson()) new JsonExporter().export(report, config.getOutputDir());
        if (config.isExportCsv())  new CsvExporter().export(pages,  config.getOutputDir());

        AppLogger.info("Done.  Results saved to: " + config.getOutputDir());
    }

    // ── CLI parsing ────────────────────────────────────────────────────────────

    private static ScraperConfig parseArgs(String[] args) {
        ScraperConfig.Builder builder = ScraperConfig.builder(args[0]);

        for (int i = 1; i < args.length; i++) {
            switch (args[i]) {
                case "--depth"     -> builder.maxDepth(Integer.parseInt(args[++i]));
                case "--pages"     -> builder.maxPages(Integer.parseInt(args[++i]));
                case "--delay"     -> builder.requestDelayMs(Long.parseLong(args[++i]));
                case "--threads"   -> builder.threadPoolSize(Integer.parseInt(args[++i]));
                case "--domain"    -> builder.allowedDomains(args[++i]);
                case "--out"       -> builder.outputDir(args[++i]);
                case "--no-robots" -> builder.respectRobotsTxt(false);
                case "--no-json"   -> builder.exportJson(false);
                case "--no-csv"    -> builder.exportCsv(false);
                default -> {
                    System.err.println("Unknown option: " + args[i]);
                    printUsage();
                    System.exit(1);
                }
            }
        }
        return builder.build();
    }

    // ── Console summary ────────────────────────────────────────────────────────

    @SuppressWarnings("unchecked")
    private static void printSummary(Map<String, Object> report, List<PageData> pages) {
        System.out.println("\n══════════════════  CRAWL SUMMARY  ══════════════════");
        System.out.println("Pages crawled      : " + report.get("totalPagesCrawled"));

        var perf = (Map<String, Object>) report.get("Performance");
        if (perf != null) {
            System.out.printf("  ✔ Success        : %s%n", perf.get("successPages"));
            System.out.printf("  ✘ Errors         : %s%n", perf.get("errorPages"));
            System.out.printf("  Avg fetch time   : %.0f ms%n", (Double) perf.get("avgFetchMs"));
            System.out.printf("  Status codes     : %s%n", perf.get("statusCodes"));
        }

        var words = (Map<String, Object>) report.get("WordFrequency");
        if (words != null) {
            System.out.println("\nTop 10 words:");
            var top = (Map<String, Long>) words.get("topWords");
            if (top != null) {
                top.entrySet().stream().limit(10)
                   .forEach(e -> System.out.printf("  %-18s %d%n", e.getKey(), e.getValue()));
            }
        }

        var links = (Map<String, Object>) report.get("LinkGraph");
        if (links != null) {
            System.out.println("\nHub pages (most linked-to):");
            var hubs = (List<String>) links.get("hubPages");
            if (hubs != null) hubs.stream().limit(5)
                    .forEach(u -> System.out.println("  " + u));
        }

        System.out.println("══════════════════════════════════════════════════════\n");
    }

    private static void printUsage() {
        System.out.println("""
            Usage: java -jar web-scraper-analyzer.jar <seedUrl> [options]

            Options:
              --depth  <n>    Max crawl depth            (default: 3)
              --pages  <n>    Max pages to scrape        (default: 100)
              --delay  <ms>   Request delay in ms        (default: 500)
              --threads <n>   Thread pool size           (default: CPU cores)
              --domain <d>    Restrict crawl to domain
              --out   <dir>   Output directory           (default: output)
              --no-robots     Ignore robots.txt
              --no-json       Skip JSON export
              --no-csv        Skip CSV export

            Example:
              java -jar web-scraper-analyzer.jar https://example.com --depth 2 --pages 50
            """);
    }
}
