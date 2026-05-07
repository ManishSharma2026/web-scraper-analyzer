package scraper.config;

import java.util.Set;

/**
 * Immutable configuration for a crawl run.
 * Uses the Builder pattern to keep construction readable and safe.
 */
public final class ScraperConfig {

    private final String seedUrl;
    private final int    maxDepth;
    private final int    maxPages;
    private final int    threadPoolSize;
    private final long   requestDelayMs;        // polite delay between requests
    private final int    maxRetriesPerPage;
    private final boolean respectRobotsTxt;
    private final Set<String> allowedDomains;   // empty = no restriction
    private final String outputDir;
    private final boolean exportJson;
    private final boolean exportCsv;

    private ScraperConfig(Builder b) {
        this.seedUrl          = b.seedUrl;
        this.maxDepth         = b.maxDepth;
        this.maxPages         = b.maxPages;
        this.threadPoolSize   = b.threadPoolSize;
        this.requestDelayMs   = b.requestDelayMs;
        this.maxRetriesPerPage= b.maxRetriesPerPage;
        this.respectRobotsTxt = b.respectRobotsTxt;
        this.allowedDomains   = Set.copyOf(b.allowedDomains);
        this.outputDir        = b.outputDir;
        this.exportJson       = b.exportJson;
        this.exportCsv        = b.exportCsv;
    }

    // ── Getters ────────────────────────────────────────────────────────────────

    public String      getSeedUrl()           { return seedUrl; }
    public int         getMaxDepth()          { return maxDepth; }
    public int         getMaxPages()          { return maxPages; }
    public int         getThreadPoolSize()    { return threadPoolSize; }
    public long        getRequestDelayMs()    { return requestDelayMs; }
    public int         getMaxRetriesPerPage() { return maxRetriesPerPage; }
    public boolean     isRespectRobotsTxt()   { return respectRobotsTxt; }
    public Set<String> getAllowedDomains()     { return allowedDomains; }
    public String      getOutputDir()         { return outputDir; }
    public boolean     isExportJson()         { return exportJson; }
    public boolean     isExportCsv()          { return exportCsv; }

    @Override
    public String toString() {
        return """
               ScraperConfig {
                 seed            = %s
                 maxDepth        = %d
                 maxPages        = %d
                 threads         = %d
                 delayMs         = %d
                 retries         = %d
                 robots.txt      = %b
                 allowedDomains  = %s
                 outputDir       = %s
               }""".formatted(seedUrl, maxDepth, maxPages, threadPoolSize,
                              requestDelayMs, maxRetriesPerPage, respectRobotsTxt,
                              allowedDomains.isEmpty() ? "any" : allowedDomains,
                              outputDir);
    }

    // ── Builder ────────────────────────────────────────────────────────────────

    public static Builder builder(String seedUrl) {
        return new Builder(seedUrl);
    }

    public static final class Builder {

        // required
        private final String seedUrl;

        // optional — sensible defaults
        private int          maxDepth         = 3;
        private int          maxPages         = 100;
        private int          threadPoolSize   = Runtime.getRuntime().availableProcessors();
        private long         requestDelayMs   = 500;
        private int          maxRetriesPerPage= 2;
        private boolean      respectRobotsTxt = true;
        private Set<String>  allowedDomains   = Set.of();
        private String       outputDir        = "output";
        private boolean      exportJson       = true;
        private boolean      exportCsv        = true;

        private Builder(String seedUrl) {
            if (seedUrl == null || seedUrl.isBlank())
                throw new IllegalArgumentException("Seed URL must not be blank.");
            this.seedUrl = seedUrl;
        }

        public Builder maxDepth(int d)              { this.maxDepth = d;              return this; }
        public Builder maxPages(int p)              { this.maxPages = p;              return this; }
        public Builder threadPoolSize(int t)        { this.threadPoolSize = t;        return this; }
        public Builder requestDelayMs(long ms)      { this.requestDelayMs = ms;       return this; }
        public Builder maxRetriesPerPage(int r)     { this.maxRetriesPerPage = r;     return this; }
        public Builder respectRobotsTxt(boolean v)  { this.respectRobotsTxt = v;      return this; }
        public Builder allowedDomains(String... ds) { this.allowedDomains = Set.of(ds); return this; }
        public Builder outputDir(String dir)        { this.outputDir = dir;           return this; }
        public Builder exportJson(boolean v)        { this.exportJson = v;            return this; }
        public Builder exportCsv(boolean v)         { this.exportCsv = v;             return this; }

        public ScraperConfig build() { return new ScraperConfig(this); }
    }
}
