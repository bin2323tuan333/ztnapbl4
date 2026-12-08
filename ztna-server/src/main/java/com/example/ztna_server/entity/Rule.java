package com.example.ztna_server.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;
import java.time.LocalTime;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "rules")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Rule {
    @Id
    @GeneratedValue
    private UUID id;

    @Column(length = 100, nullable = false, unique = true)
    private String name;

    @Column(length = 255)
    private String description;

    @Column(nullable = false)
    @Builder.Default
    private boolean enabled = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private Instant updatedAt = Instant.now();

    @Column(name = "expires_at")
    private Instant expiresAt;

    /** Khung giờ được truy cập trong ngày (cả hai null: không giới hạn). from > to nghĩa là qua đêm, ví dụ 22:00–06:00. */
    @Column(name = "allowed_from")
    private LocalTime allowedFrom;

    @Column(name = "allowed_to")
    private LocalTime allowedTo;

    /** Các dải IP của máy người dùng được truy cập, cách nhau bởi dấu phẩy (null: mọi IP). */
    @Column(name = "allowed_cidrs", length = 500)
    private String allowedCidrs;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "rule_users",
            joinColumns = @JoinColumn(name = "rule_id"),
            inverseJoinColumns = @JoinColumn(name = "user_id")
    )
    private Set<User> users;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "rule_resources",
            joinColumns = @JoinColumn(name = "rule_id"),
            inverseJoinColumns = @JoinColumn(name = "resource_id")
    )
    private Set<Resource> resources;
}