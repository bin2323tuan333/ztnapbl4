package org.example.tunnel;

import io.netty.handler.ssl.SslContext;
import io.netty.handler.ssl.SslContextBuilder;
import io.netty.handler.ssl.util.InsecureTrustManagerFactory;
import org.example.AgentConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.net.ssl.SSLException;

/**
 * Tạo SslContext cho kết nối wss://.
 * Có SERVER_CERT thì chỉ tin đúng chứng chỉ đó (ghim chứng chỉ tự ký của server);
 * không có thì dùng kho CA mặc định của JVM.
 */
final class ClientSsl {
    private static final Logger log = LoggerFactory.getLogger(ClientSsl.class);

    private ClientSsl() {}

    static SslContext build(AgentConfig config) throws SSLException {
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
