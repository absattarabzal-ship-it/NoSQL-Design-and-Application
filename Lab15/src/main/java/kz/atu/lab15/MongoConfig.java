package kz.atu.lab15;

import com.mongodb.ConnectionString;
import com.mongodb.MongoClientSettings;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoDatabase;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

public class MongoConfig {
    private static final Map<String, String> DOT_ENV = loadDotEnv();
    private static MongoClient sharedClient;

    private MongoConfig() {
    }

    public static String getUri() {
        return getSetting("MONGO_URI", "mongodb://localhost:27017");
    }

    public static String getDatabaseName() {
        return getSetting("MONGO_DB", "lab15_demo");
    }

    public static int getConnectTimeoutMs() {
        String raw = getSetting("MONGO_CONNECT_TIMEOUT_MS", "3000");
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            return 3000;
        }
    }

    public static MongoClient createClient() {
        return createClient(getUri(), getConnectTimeoutMs());
    }

    public static MongoClient createClient(String uri, int timeoutMs) {
        ConnectionString connString = new ConnectionString(uri);
        MongoClientSettings settings = MongoClientSettings.builder()
                .applyConnectionString(connString)
                .applyToClusterSettings(builder ->
                        builder.serverSelectionTimeout(timeoutMs, TimeUnit.MILLISECONDS))
                .build();
        return MongoClients.create(settings);
    }

    public static MongoDatabase getDatabase(MongoClient client) {
        return client.getDatabase(getDatabaseName());
    }

    public static MongoDatabase getDatabase() {
        if (sharedClient == null) {
            sharedClient = createClient();
        }
        return sharedClient.getDatabase(getDatabaseName());
    }

    public static void close() {
        if (sharedClient != null) {
            sharedClient.close();
            sharedClient = null;
        }
    }

    private static String getSetting(String key, String defaultValue) {
        String envVal = System.getenv(key);
        if (envVal != null && !envVal.isBlank()) {
            return envVal.trim();
        }
        String dotEnvVal = DOT_ENV.get(key);
        if (dotEnvVal != null && !dotEnvVal.isBlank()) {
            return dotEnvVal.trim();
        }
        return defaultValue;
    }

    private static Map<String, String> loadDotEnv() {
        Map<String, String> map = new HashMap<>();
        Path envPath = Path.of(".env");
        if (!Files.exists(envPath)) {
            return map;
        }
        try {
            for (String line : Files.readAllLines(envPath)) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#") || !trimmed.contains("=")) {
                    continue;
                }
                int idx = trimmed.indexOf('=');
                String k = trimmed.substring(0, idx).trim();
                String v = trimmed.substring(idx + 1).trim();
                map.put(k, v);
            }
        } catch (Exception ignored) {
        }
        return map;
    }
}