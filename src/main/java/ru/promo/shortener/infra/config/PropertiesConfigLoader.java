package ru.promo.shortener.infra.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class PropertiesConfigLoader {

    private PropertiesConfigLoader() {
    }

    public static AppConfig load(Path externalPath) throws IOException {
        Properties props = new Properties();

        if (externalPath != null && Files.exists(externalPath)) {
            try (InputStream in = Files.newInputStream(externalPath)) {
                props.load(in);
            }
        } else {
            try (InputStream in = PropertiesConfigLoader.class.getResourceAsStream("/application.properties")) {
                if (in == null) {
                    throw new IOException("application.properties not found in classpath");
                }
                props.load(in);
            }
        }

        long ttlSeconds = getLong(props, "shortener.ttlSeconds", 86400);
        long cleanupIntervalSeconds = getLong(props, "shortener.cleanupIntervalSeconds", 10);
        String baseUrl = getString(props, "shortener.baseUrl", "http://clck.ru/");
        int codeLength = getInt(props, "shortener.codeLength", 7);
        int defaultMaxClicks = getInt(props, "shortener.defaultMaxClicks", 10);
        int maxClicksUpperBound = getInt(props, "shortener.maxClicksUpperBound", 1_000_000);
        String userIdFile = getString(props, "shortener.userIdFile", ".shortener/user-id.txt");
        int notificationsMax = getInt(props, "shortener.notificationsMax", 100);

        return new AppConfig(ttlSeconds, cleanupIntervalSeconds, baseUrl, codeLength, defaultMaxClicks,
                maxClicksUpperBound, userIdFile, notificationsMax);
    }

    private static String getString(Properties props, String key, String def) {
        return props.getProperty(key, def).trim();
    }

    private static int getInt(Properties props, String key, int def) {
        String s = props.getProperty(key);
        if (s == null)
            return def;
        return Integer.parseInt(s.trim());
    }

    private static long getLong(Properties props, String key, long def) {
        String s = props.getProperty(key);
        if (s == null)
            return def;
        return Long.parseLong(s.trim());
    }
}
