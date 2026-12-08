package com.example.ztna_server.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.ZoneId;
import java.util.List;

/**
 * Cấu hình riêng của ZTNA (khối "ztna:" trong application.yaml, mỗi giá trị đọc được từ biến môi trường).
 *
 * @param connectorPort cổng WebSocket cho Connector (0: cổng ngẫu nhiên, dùng trong test)
 * @param agentPort     cổng WebSocket cho Agent (0: cổng ngẫu nhiên, dùng trong test)
 * @param corsOrigins   các origin của frontend được gọi API (cho phép dấu *, ví dụ http://*:3000)
 * @param timezone      múi giờ dùng để xét khung giờ truy cập của rule
 * @param tls           cấu hình TLS cho REST và hai cổng WebSocket
 */
@ConfigurationProperties(prefix = "ztna")
public record ZtnaProperties(
        Integer connectorPort,
        Integer agentPort,
        List<String> corsOrigins,
        String timezone,
        Tls tls
) {
    public ZtnaProperties {
        if (connectorPort == null) connectorPort = 8443;
        if (agentPort == null) agentPort = 9443;
        if (corsOrigins == null || corsOrigins.isEmpty()) corsOrigins = List.of("http://*:3000", "https://*:3000");
        if (timezone == null || timezone.isBlank()) timezone = "Asia/Ho_Chi_Minh";
        if (tls == null) tls = new Tls(false, null, null, null);
    }

    public ZoneId zoneId() {
        return ZoneId.of(timezone);
    }

    /**
     * @param enabled   bật TLS (HTTPS cho REST, WSS cho Agent và Connector)
     * @param certFile  file chứng chỉ PEM; chưa có thì server tự tạo chứng chỉ tự ký khi khởi động
     * @param keyFile   file khoá riêng PEM (PKCS#8)
     * @param hostnames tên miền / IP thêm vào chứng chỉ tự tạo, cách nhau bởi dấu phẩy
     */
    public record Tls(boolean enabled, String certFile, String keyFile, String hostnames) {
        public Tls {
            if (certFile == null || certFile.isBlank()) certFile = "certs/server.crt";
            if (keyFile == null || keyFile.isBlank()) keyFile = "certs/server.key";
        }
    }
}
