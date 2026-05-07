package scraper.util;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * Minimal thread-safe logger.  Keeps all output on {@code System.out}
 * so the console stays readable during a crawl.
 */
public final class AppLogger {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("HH:mm:ss");

    private AppLogger() {}

    public static void info(String msg) {
        log("INFO ", msg);
    }

    public static void warn(String msg) {
        log("WARN ", msg);
    }

    public static void error(String msg) {
        log("ERROR", msg);
    }

    private static synchronized void log(String level, String msg) {
        System.out.printf("[%s] [%s] [%s] %s%n",
                LocalTime.now().format(FMT),
                level,
                Thread.currentThread().getName(),
                msg);
    }
}
