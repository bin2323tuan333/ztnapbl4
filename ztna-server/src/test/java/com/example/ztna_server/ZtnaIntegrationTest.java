package com.example.ztna_server;

import com.example.ztna_server.entity.Connector;
import com.example.ztna_server.entity.Resource;
import com.example.ztna_server.entity.Rule;
import com.example.ztna_server.entity.User;
import com.example.ztna_server.enums.ResourceType;
import com.example.ztna_server.enums.Role;
import com.example.ztna_server.repository.ConnectorRepository;
import com.example.ztna_server.repository.ResourceRepository;
import com.example.ztna_server.repository.RuleRepository;
import com.example.ztna_server.repository.UserRepository;
import com.example.ztna_server.service.RuleService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Chạy cả ứng dụng (H2, không TLS, cổng ngẫu nhiên): đăng nhập qua REST thật và kiểm quyền theo rule có điều kiện ngữ cảnh.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ZtnaIntegrationTest {

    @Autowired Environment env;
    @Autowired UserRepository userRepository;
    @Autowired ConnectorRepository connectorRepository;
    @Autowired ResourceRepository resourceRepository;
    @Autowired RuleRepository ruleRepository;
    @Autowired RuleService ruleService;
    @Autowired PasswordEncoder passwordEncoder;

    private final HttpClient http = HttpClient.newHttpClient();

    private String baseUrl() {
        return "http://localhost:" + env.getProperty("local.server.port");
    }

    private HttpResponse<String> send(String method, String path, String json, String token) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(baseUrl() + path))
                .header("Content-Type", "application/json")
                .method(method, json == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(json));
        if (token != null) b.header("Authorization", "Bearer " + token);
        return http.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    private User createUser(String username, String password) {
        Instant now = Instant.now();
        return userRepository.save(User.builder().username(username).fullName(username)
                .password(passwordEncoder.encode(password)).email(username + "@test.local")
                .enabled(true).role(Role.USER).createdAt(now).updatedAt(now).build());
    }

    private static String login(String username, String password) {
        return "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}";
    }

    @Test
    void dangNhapTenKhongTonTaiTra401KhongPhai500() throws Exception {
        HttpResponse<String> res = send("POST", "/api/v1/auth/login", login("khong-ton-tai-" + UUID.randomUUID(), "x"), null);
        assertEquals(401, res.statusCode(), res.body());
        assertTrue(res.body().contains("AUTH_001"), res.body());
    }

    @Test
    void saiMatKhauNamLanThiBiKhoa429() throws Exception {
        createUser("brute", "dung-mat-khau");
        for (int i = 0; i < 5; i++) {
            assertEquals(401, send("POST", "/api/v1/auth/login", login("brute", "sai"), null).statusCode());
        }
        HttpResponse<String> locked = send("POST", "/api/v1/auth/login", login("brute", "dung-mat-khau"), null);
        assertEquals(429, locked.statusCode(), locked.body());
        assertTrue(locked.body().contains("AUTH_012"));
    }

    @Test
    void doiMatKhauCanMatKhauCuDung() throws Exception {
        createUser("doimk", "matkhau-cu");
        HttpResponse<String> ok = send("POST", "/api/v1/auth/login", login("doimk", "matkhau-cu"), null);
        assertEquals(200, ok.statusCode(), ok.body());
        Matcher m = Pattern.compile("\"accessToken\"\\s*:\\s*\"([^\"]+)\"").matcher(ok.body());
        assertTrue(m.find(), ok.body());
        String token = m.group(1);

        HttpResponse<String> wrong = send("PATCH", "/api/v1/users/me/password",
                "{\"currentPassword\":\"sai\",\"newPassword\":\"matkhau-moi\"}", token);
        assertEquals(400, wrong.statusCode());
        assertTrue(wrong.body().contains("USR_006"));

        HttpResponse<String> changed = send("PATCH", "/api/v1/users/me/password",
                "{\"currentPassword\":\"matkhau-cu\",\"newPassword\":\"matkhau-moi\"}", token);
        assertEquals(200, changed.statusCode(), changed.body());

        assertEquals(401, send("POST", "/api/v1/auth/login", login("doimk", "matkhau-cu"), null).statusCode());
        assertEquals(200, send("POST", "/api/v1/auth/login", login("doimk", "matkhau-moi"), null).statusCode());
    }

    @Test
    void ruleCoDaiIpVaKhungGioDuocApDung() {
        User user = createUser("ctx-user", "x");
        Connector con = connectorRepository.save(Connector.builder().name("ctx-con").connectionString("ctx-token-" + UUID.randomUUID()).enabled(true).build());
        Resource app = resourceRepository.save(Resource.builder().name("ctx-app").type(ResourceType.WEB)
                .host("localhost").port(18080).enabled(true).connector(con).build());

        assertFalse(ruleService.checkAccess(user.getId(), app.getId(), "10.1.2.3").allowed(), "Chưa có rule thì bị chặn");

        Rule rule = ruleRepository.save(Rule.builder().name("ctx-rule").users(Set.of(user)).resources(Set.of(app))
                .allowedCidrs("10.0.0.0/8").build());
        assertTrue(ruleService.checkAccess(user.getId(), app.getId(), "10.1.2.3").allowed());
        RuleService.AccessDecision outside = ruleService.checkAccess(user.getId(), app.getId(), "192.168.1.5");
        assertFalse(outside.allowed());
        assertTrue(outside.reason().contains("192.168.1.5"), outside.reason());

        LocalTime now = LocalTime.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        rule.setAllowedCidrs(null);
        rule.setAllowedFrom(now.plusHours(2));
        rule.setAllowedTo(now.plusHours(3));
        ruleRepository.save(rule);
        assertFalse(ruleService.checkAccess(user.getId(), app.getId(), "10.1.2.3").allowed(), "Ngoài khung giờ thì bị chặn");

        rule.setAllowedFrom(now.minusHours(1));
        rule.setAllowedTo(now.plusHours(1));
        ruleRepository.save(rule);
        assertTrue(ruleService.checkAccess(user.getId(), app.getId(), "10.1.2.3").allowed(), "Trong khung giờ thì được");

        rule.setEnabled(false);
        ruleRepository.save(rule);
        assertFalse(ruleService.checkAccess(user.getId(), app.getId(), "10.1.2.3").allowed(), "Rule tắt thì bị chặn");
    }
}
