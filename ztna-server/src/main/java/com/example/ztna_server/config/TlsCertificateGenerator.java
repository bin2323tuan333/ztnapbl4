package com.example.ztna_server.config;

import lombok.extern.slf4j.Slf4j;
import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.asn1.x509.BasicConstraints;
import org.bouncycastle.asn1.x509.ExtendedKeyUsage;
import org.bouncycastle.asn1.x509.Extension;
import org.bouncycastle.asn1.x509.GeneralName;
import org.bouncycastle.asn1.x509.GeneralNames;
import org.bouncycastle.asn1.x509.KeyPurposeId;
import org.bouncycastle.asn1.x509.KeyUsage;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder;
import org.bouncycastle.openssl.jcajce.JcaPEMWriter;
import org.bouncycastle.openssl.jcajce.JcaPKCS8Generator;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;

import java.io.IOException;
import java.io.StringWriter;
import java.math.BigInteger;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Tạo chứng chỉ tự ký cho server khi chưa có. Chứng chỉ chứa localhost, tên máy, mọi IP của máy
 * và các tên thêm trong TLS_HOSTNAMES. Agent và Connector tin đúng chứng chỉ này (ghim chứng chỉ)
 * qua biến SERVER_CERT, nên không cần CA.
 */
@Slf4j
public final class TlsCertificateGenerator {

    private TlsCertificateGenerator() {}

    public static void ensureCertificate(Path certFile, Path keyFile, String extraHostnames) {
        try {
            if (Files.exists(certFile) && Files.exists(keyFile)) {
                log.info("[TLS] Dùng chứng chỉ có sẵn: {} (SHA-256 {})", certFile.toAbsolutePath(), fingerprint(certFile));
                return;
            }
            generate(certFile, keyFile, extraHostnames);
            log.info("[TLS] Đã tạo chứng chỉ tự ký: {} (SHA-256 {})", certFile.toAbsolutePath(), fingerprint(certFile));
            log.info("[TLS] Chép file này sang máy chạy Agent/Connector và đặt biến SERVER_CERT trỏ tới nó");
        } catch (Exception e) {
            throw new IllegalStateException("Không tạo được chứng chỉ TLS tại " + certFile.toAbsolutePath(), e);
        }
    }

    private static void generate(Path certFile, Path keyFile, String extraHostnames) throws Exception {
        KeyPairGenerator kpg = KeyPairGenerator.getInstance("RSA");
        kpg.initialize(2048, new SecureRandom());
        KeyPair keyPair = kpg.generateKeyPair();

        Set<String> dnsNames = new LinkedHashSet<>();
        Set<String> ips = new LinkedHashSet<>(List.of("127.0.0.1", "0:0:0:0:0:0:0:1"));
        dnsNames.add("localhost");
        try {
            dnsNames.add(InetAddress.getLocalHost().getHostName());
        } catch (Exception ignored) {
            // Không lấy được tên máy thì chỉ dùng IP
        }
        for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
            for (InetAddress addr : Collections.list(ni.getInetAddresses())) {
                ips.add(addr.getHostAddress().replaceAll("%.*$", ""));
            }
        }
        if (extraHostnames != null) {
            for (String h : extraHostnames.split(",")) {
                String name = h.trim();
                if (name.isEmpty()) continue;
                if (name.matches("[0-9.]+") || name.contains(":")) ips.add(name);
                else dnsNames.add(name);
            }
        }

        List<GeneralName> sans = new ArrayList<>();
        dnsNames.forEach(d -> sans.add(new GeneralName(GeneralName.dNSName, d)));
        ips.forEach(ip -> sans.add(new GeneralName(GeneralName.iPAddress, ip)));

        Instant now = Instant.now();
        X500Name subject = new X500Name("CN=ZTNA Server, O=PBL4");
        JcaX509v3CertificateBuilder builder = new JcaX509v3CertificateBuilder(
                subject,
                new BigInteger(64, new SecureRandom()),
                Date.from(now.minus(Duration.ofDays(1))),
                Date.from(now.plus(Duration.ofDays(3650))),
                subject,
                keyPair.getPublic());
        builder.addExtension(Extension.basicConstraints, true, new BasicConstraints(false));
        builder.addExtension(Extension.keyUsage, true,
                new KeyUsage(KeyUsage.digitalSignature | KeyUsage.keyEncipherment));
        builder.addExtension(Extension.extendedKeyUsage, false, new ExtendedKeyUsage(KeyPurposeId.id_kp_serverAuth));
        builder.addExtension(Extension.subjectAlternativeName, false,
                new GeneralNames(sans.toArray(new GeneralName[0])));

        X509CertificateHolder holder = builder.build(
                new JcaContentSignerBuilder("SHA256withRSA").build(keyPair.getPrivate()));
        X509Certificate cert = (X509Certificate) CertificateFactory.getInstance("X.509")
                .generateCertificate(new java.io.ByteArrayInputStream(holder.getEncoded()));

        if (certFile.toAbsolutePath().getParent() != null) Files.createDirectories(certFile.toAbsolutePath().getParent());
        if (keyFile.toAbsolutePath().getParent() != null) Files.createDirectories(keyFile.toAbsolutePath().getParent());
        Files.writeString(certFile, toPem(cert), StandardCharsets.US_ASCII);
        Files.writeString(keyFile, toPem(new JcaPKCS8Generator(keyPair.getPrivate(), null).generate()),
                StandardCharsets.US_ASCII);
    }

    private static String toPem(Object obj) throws IOException {
        StringWriter sw = new StringWriter();
        try (JcaPEMWriter writer = new JcaPEMWriter(sw)) {
            writer.writeObject(obj);
        }
        return sw.toString();
    }

    public static String fingerprint(Path certFile) throws Exception {
        try (var in = Files.newInputStream(certFile)) {
            X509Certificate cert = (X509Certificate) CertificateFactory.getInstance("X.509").generateCertificate(in);
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(cert.getEncoded());
            return HexFormat.ofDelimiter(":").withUpperCase().formatHex(digest);
        }
    }
}
