package com.example.ws;

import com.example.configuration.ConnectorConfig;
import io.netty.handler.ssl.SslContext;
import io.netty.handler.ssl.SslContextBuilder;
import io.netty.handler.ssl.util.InsecureTrustManagerFactory;
import lombok.extern.slf4j.Slf4j;

import javax.net.ssl.SSLException;

/**
 * Tạo SslContext cho kết nối wss://.
 * Có SERVER_CERT thì chỉ tin đúng chứng chỉ đó (ghim chứng chỉ tự ký của server);
 * không có thì dùng kho CA mặc định của JVM.
 */
@Slf4j
public final class ClientSsl {

    private ClientSsl() {}

    public static SslContext build(ConnectorConfig config) throws SSLException {
        SslContextBuilder builder = SslContextBuilder.forClient();
        if (config.isTlsInsecure()) {
            log.warn("TLS_INSECURE=true: KHÔNG kiểm chứng chỉ server, chỉ dùng khi thử nghiệm.");
            builder.trustManager(InsecureTrustManagerFactory.INSTANCE);
        } else if (config.getServerCert() != null) {
            log.info("Ghim chứng chỉ server: {}", config.getServerCert().toAbsolutePath());
            builder.trustManager(config.getServerCert().toFile());
        } else {
            log.info("Không có SERVER_CERT, dùng kho CA mặc định của Java.");
        }
        return builder.build();
    }
}
