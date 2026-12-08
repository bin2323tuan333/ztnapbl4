package com.example.ztna_server;

import com.example.ztna_server.config.TlsCertificateGenerator;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.event.ApplicationEnvironmentPreparedEvent;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.ApplicationListener;
import org.springframework.core.env.Environment;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.nio.file.Path;

@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
public class ZtnaServerApplication {

    public static void main(String[] args) {
        hintConsoleEncoding();
        SpringApplication app = new SpringApplication(ZtnaServerApplication.class);
        // Tạo chứng chỉ TLS (nếu bật TLS mà chưa có) trước khi Tomcat và Netty đọc nó
        app.addListeners((ApplicationListener<ApplicationEnvironmentPreparedEvent>) event ->
                prepareTls(event.getEnvironment()));
        app.run(args);
    }

    static void prepareTls(Environment env) {
        if (!env.getProperty("ztna.tls.enabled", Boolean.class, false)) {
            return;
        }
        TlsCertificateGenerator.ensureCertificate(
                Path.of(env.getProperty("ztna.tls.cert-file", "certs/server.crt")),
                Path.of(env.getProperty("ztna.tls.key-file", "certs/server.key")),
                env.getProperty("ztna.tls.hostnames", ""));
    }

    /** Console Windows chưa ở UTF-8 thì log tiếng Việt thành dấu "?": nhắc bằng chữ không dấu. */
    private static void hintConsoleEncoding() {
        String enc = System.getProperty("stdout.encoding", System.getProperty("sun.stdout.encoding"));
        if (System.console() != null && enc != null && !enc.toUpperCase().contains("UTF")
                && System.getProperty("os.name", "").startsWith("Windows")) {
            System.err.println("[Goi y] Chay lenh 'chcp 65001' truoc khi chay java de log tieng Viet hien dung dau.");
        }
    }
}
