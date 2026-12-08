package org.example;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Cấu hình Agent, đọc theo thứ tự: tham số dòng lệnh → biến môi trường → mặc định.
 * <ul>
 *   <li>{@code SERVER_URL} (args[0]): địa chỉ WS của server, ví dụ {@code wss://192.168.1.10:9443/app}.</li>
 *   <li>{@code SERVER_CERT} (args[1]): file chứng chỉ PEM của server để ghim (mặc định {@code certs/server.crt} nếu có).</li>
 *   <li>{@code TLS_INSECURE=true}: bỏ kiểm chứng chỉ (chỉ dùng khi thử nghiệm).</li>
 *   <li>{@code AGENT_HTTP_PORT}: cổng HTTP local mà Portal gọi (mặc định 9999).</li>
 *   <li>{@code AGENT_LOCAL_IDLE_MINUTES}: cổng local không ai dùng sau bao nhiêu phút thì đóng (mặc định 10).</li>
 *   <li>{@code AGENT_SSH_USER}, {@code AGENT_MYSQL_USER}: tài khoản điền sẵn khi mở ssh/mysql.</li>
 * </ul>
 */
public final class AgentConfig {
    public static final String DEFAULT_GATEWAY_URL = "wss://localhost:9443/app";
    private static final String DEFAULT_CERT = "certs/server.crt";

    private static AgentConfig instance;

    private final String gatewayUrl;
    private final Path serverCert;
    private final boolean tlsInsecure;
    private final int httpPort;
    private final int localIdleMinutes;
    private final String sshUser;
    private final String mysqlUser;

    private AgentConfig(String[] args) {
        this.gatewayUrl = pick(args, 0, "SERVER_URL", DEFAULT_GATEWAY_URL);
        validate(gatewayUrl);

        String cert = pick(args, 1, "SERVER_CERT", null);
        if (cert != null) {
            this.serverCert = Path.of(cert);
            if (!Files.isRegularFile(serverCert)) {
                throw new IllegalArgumentException("Không thấy file chứng chỉ: " + serverCert.toAbsolutePath());
            }
        } else {
            Path def = Path.of(DEFAULT_CERT);
            this.serverCert = Files.isRegularFile(def) ? def : null;
        }
        this.tlsInsecure = Boolean.parseBoolean(System.getenv("TLS_INSECURE"));
        this.httpPort = intEnv("AGENT_HTTP_PORT", 9999);
        this.localIdleMinutes = intEnv("AGENT_LOCAL_IDLE_MINUTES", 10);
        this.sshUser = pick(null, -1, "AGENT_SSH_USER", "admin");
        this.mysqlUser = pick(null, -1, "AGENT_MYSQL_USER", "root");
    }

    public static synchronized AgentConfig load(String[] args) {
        instance = new AgentConfig(args);
        return instance;
    }

    public static synchronized AgentConfig getInstance() {
        if (instance == null) instance = new AgentConfig(new String[0]);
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

    private static int intEnv(String env, int fallback) {
        String value = System.getenv(env);
        if (value == null || value.isBlank()) return fallback;
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(env + " phải là số nguyên, nhận: " + value);
        }
    }

    private static void validate(String url) {
        URI uri;
        try {
            uri = URI.create(url);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Địa chỉ Server không hợp lệ: " + url
                    + ". Ví dụ đúng: wss://192.168.1.10:9443/app", e);
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase();
        if (!(scheme.equals("ws") || scheme.equals("wss")) || uri.getHost() == null) {
            throw new IllegalArgumentException("Địa chỉ Server phải có dạng wss://<host>:<port>/app (hoặc ws:// khi tắt TLS), nhận: " + url);
        }
    }

    public String getGatewayUrl() { return gatewayUrl; }
    public boolean isSecure() { return gatewayUrl.toLowerCase().startsWith("wss://"); }
    public Path getServerCert() { return serverCert; }
    public boolean isTlsInsecure() { return tlsInsecure; }
    public int getHttpPort() { return httpPort; }
    public int getLocalIdleMinutes() { return localIdleMinutes; }
    public String getSshUser() { return sshUser; }
    public String getMysqlUser() { return mysqlUser; }
}
