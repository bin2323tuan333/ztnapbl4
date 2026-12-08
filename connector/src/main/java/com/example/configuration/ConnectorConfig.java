package com.example.configuration;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Cấu hình Connector, đọc theo thứ tự: tham số dòng lệnh → biến môi trường → mặc định.
 * <ul>
 *   <li>{@code SERVER_URL} (args[0]): địa chỉ WS của server, ví dụ {@code wss://192.168.1.10:8443/connector}.</li>
 *   <li>{@code CONNECTOR_TOKEN} (args[1]): chuỗi kết nối của connector (bắt buộc).</li>
 *   <li>{@code SERVER_CERT}: file chứng chỉ PEM của server để ghim (mặc định {@code certs/server.crt} nếu có).</li>
 *   <li>{@code TLS_INSECURE=true}: bỏ kiểm chứng chỉ (chỉ dùng khi thử nghiệm).</li>
 * </ul>
 */
public final class ConnectorConfig {

    private static final String DEFAULT_SERVER_URL = "wss://localhost:8443/connector";
    private static final String DEFAULT_CERT = "certs/server.crt";

    private static ConnectorConfig instance;

    private final String serverUrl;
    private final String token;
    private final Path serverCert;
    private final boolean tlsInsecure;

    private ConnectorConfig(String[] args) {
        this.serverUrl = pick(args, 0, "SERVER_URL", DEFAULT_SERVER_URL);
        this.token = pick(args, 1, "CONNECTOR_TOKEN", null);
        String cert = pick(null, -1, "SERVER_CERT", null);
        if (cert != null) {
            this.serverCert = Path.of(cert);
        } else {
            Path def = Path.of(DEFAULT_CERT);
            this.serverCert = Files.isRegularFile(def) ? def : null;
        }
        this.tlsInsecure = Boolean.parseBoolean(System.getenv("TLS_INSECURE"));
    }

    public static synchronized ConnectorConfig init(String[] args) {
        instance = new ConnectorConfig(args);
        return instance;
    }

    public static synchronized ConnectorConfig getInstance() {
        if (instance == null) instance = new ConnectorConfig(new String[0]);
        return instance;
    }

    private static String pick(String[] args, int index, String env, String fallback) {
        if (args != null && index >= 0 && args.length > index && !args[index].isBlank()) {
            return args[index].trim();
        }
        String value = System.getenv(env);
        if (value != null && !value.isBlank()) return value.trim();
        return fallback;
    }

    public String getServerUrl() { return serverUrl; }
    public String getToken() { return token; }
    public Path getServerCert() { return serverCert; }
    public boolean isTlsInsecure() { return tlsInsecure; }
}
