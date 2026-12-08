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
}
