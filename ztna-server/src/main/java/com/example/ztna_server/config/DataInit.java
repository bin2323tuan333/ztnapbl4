package com.example.ztna_server.config;

import com.example.ztna_server.entity.Connector;
import com.example.ztna_server.entity.Resource;
import com.example.ztna_server.entity.User;
import com.example.ztna_server.enums.ResourceType;
import com.example.ztna_server.enums.Role;
import com.example.ztna_server.repository.ConnectorRepository;
import com.example.ztna_server.repository.ResourceRepository;
import com.example.ztna_server.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

/** Tạo dữ liệu demo (connector, 3 ứng dụng, 5 tài khoản) khi database còn trống. */
@Slf4j
@Component
@RequiredArgsConstructor
public class DataInit implements CommandLineRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final ResourceRepository resourceRepository;
    private final ConnectorRepository connectorRepository;

    @Override
    public void run(String... args) {

        Connector defaultConnector;
        if (connectorRepository.count() == 0) {
            defaultConnector = Connector.builder()
                    .name("Local Agent Demo")
                    .connectionString("toilaconnector1")
                    .enabled(true)
                    .build();
            defaultConnector = connectorRepository.save(defaultConnector);
            log.info("[DataInit] Đã thêm connector demo");
        } else {
            defaultConnector = connectorRepository.findAll().get(0);
        }

        Resource web, ssh, mysql;
        if (resourceRepository.count() == 0) {
            web = Resource.builder()
                    .name("Demo Web Nginx").type(ResourceType.WEB)
                    .description("Trang web demo chạy Nginx Alpine (Cổng 8082)")
                    .host("localhost").port(8082).enabled(true).connector(defaultConnector).build();

            ssh = Resource.builder()
                    .name("Demo SSH Server").type(ResourceType.SSH)
                    .description("Máy chủ Linux giả lập SSH (Cổng 8083)")
                    .host("localhost").port(8083).enabled(true).connector(defaultConnector).build();

            mysql = Resource.builder()
                    .name("Demo Database MySQL").type(ResourceType.MYSQL)
                    .description("Cơ sở dữ liệu MySQL 8.0 (Cổng 8081)")
                    .host("localhost").port(8081).enabled(true).connector(defaultConnector).build();

            resourceRepository.saveAll(List.of(web, ssh, mysql));
            log.info("[DataInit] Đã thêm 3 ứng dụng demo");
        } else {
            List<Resource> existingResources = resourceRepository.findAll();
            web = existingResources.stream().filter(r -> r.getType() == ResourceType.WEB).findFirst().orElse(null);
            ssh = existingResources.stream().filter(r -> r.getType() == ResourceType.SSH).findFirst().orElse(null);
            mysql = existingResources.stream().filter(r -> r.getType() == ResourceType.MYSQL).findFirst().orElse(null);
        }


        if (userRepository.count() > 0) {
            log.info("[DataInit] Đã có người dùng, bỏ qua tạo tài khoản demo");
            return;
        }

        Instant now = Instant.now();

        User adminUser = User.builder()
                .username("admin").fullName("Quản trị viên").password(passwordEncoder.encode("123"))
                .email("admin@ztna.com").enabled(true).role(Role.ADMIN).createdAt(now).updatedAt(now).build();

        User normalUser = User.builder()
                .username("user").fullName("Người dùng A").password(passwordEncoder.encode("123"))
                .email("user@ztna.com").enabled(true).createdAt(now).updatedAt(now).build();

        User alice = User.builder()
                .username("alice").fullName("Alice Nguyen").password(passwordEncoder.encode("alice123"))
                .email("alice@ztna.com").enabled(true).createdAt(now).updatedAt(now).build();

        User bob = User.builder()
                .username("bob").fullName("Bob Tran").password(passwordEncoder.encode("bob123"))
                .email("bob@ztna.com").enabled(true).createdAt(now).updatedAt(now).build();

        User lockedUser = User.builder()
                .username("locked").fullName("Tài khoản bị khóa").password(passwordEncoder.encode("locked123"))
                .email("locked@ztna.com").enabled(false).createdAt(now).updatedAt(now).build();

        userRepository.saveAll(List.of(adminUser, normalUser, alice, bob, lockedUser));
    }
}