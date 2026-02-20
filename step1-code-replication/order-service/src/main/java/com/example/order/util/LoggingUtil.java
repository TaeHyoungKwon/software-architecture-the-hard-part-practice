package com.example.order.util;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class LoggingUtil {

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public static void log(String method, String uri, long durationMs) {
        String timestamp = LocalDateTime.now().format(FORMATTER);
        System.out.printf("[%s] %s %s (took %dms)%n", timestamp, method, uri, durationMs);
    }
}
