package com.example.payment.util;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class LoggingUtil {

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public static void log(String method, String uri) {
        String timestamp = LocalDateTime.now().format(FORMATTER);
        System.out.printf("[%s] %s %s%n", timestamp, method, uri);
    }
}
