package com.example.ztna_server.service;

import com.example.ztna_server.config.ZtnaProperties;
import com.example.ztna_server.dto.request.rule.RuleCreationRequest;
import com.example.ztna_server.dto.request.rule.RuleResourceAssignmentRequest;
import com.example.ztna_server.dto.request.rule.RuleUpdateRequest;
import com.example.ztna_server.dto.request.rule.RuleUserAssignmentRequest;
import com.example.ztna_server.dto.response.rule.RuleDetailResponse;
import com.example.ztna_server.dto.response.rule.RuleSummaryResponse;
import com.example.ztna_server.entity.Resource;
import com.example.ztna_server.entity.Rule;
import com.example.ztna_server.entity.User;
import com.example.ztna_server.enums.TargetType;
import com.example.ztna_server.event.AccessPolicyChangedEvent;
import com.example.ztna_server.exception.AppException;
import com.example.ztna_server.exception.ErrorCode;
import com.example.ztna_server.mapper.RuleMapper;
import com.example.ztna_server.repository.ResourceRepository;
import com.example.ztna_server.repository.RuleRepository;
import com.example.ztna_server.repository.UserRepository;
import com.example.ztna_server.security.IpRange;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalTime;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class RuleService {

    /** Kết quả kiểm quyền: allowed = false thì reason là lý do từ chối (hiện cho người dùng và ghi log). */
    public record AccessDecision(boolean allowed, String reason) {
        static AccessDecision allow() { return new AccessDecision(true, null); }
        static AccessDecision deny(String reason) { return new AccessDecision(false, reason); }
    }

    private final RuleRepository ruleRepository;
    private final UserRepository userRepository;
    private final ResourceRepository resourceRepository;
    private final RuleMapper ruleMapper;
    private final AuditService auditService;
    private final ApplicationEventPublisher eventPublisher;
    private final ZtnaProperties properties;

    @Transactional(readOnly = true)
    public List<RuleSummaryResponse> getAllRules() {
        return ruleRepository.findAll().stream()
                .map(ruleMapper::toSummaryResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public RuleDetailResponse getRuleDetail(UUID id) {
        return ruleMapper.toDetailResponse(findRule(id));
    }

    @Transactional
    public RuleDetailResponse createRule(RuleCreationRequest request) {
        String name = request.getName().trim();
        if (ruleRepository.existsByName(name)) {
            throw new AppException(ErrorCode.RULE_EXISTED);
        }
        validateExpiry(request.getExpiresAt());
        validateContext(request.getAllowedFrom(), request.getAllowedTo(), request.getAllowedCidrs());

        Rule rule = ruleMapper.toEntity(request);
        rule.setName(name);
        rule.setDescription(trimToNull(request.getDescription()));
        rule.setEnabled(request.getEnabled() == null || request.getEnabled());
        rule.setAllowedCidrs(normalizeCidrs(request.getAllowedCidrs()));
        rule.setCreatedAt(Instant.now());
        rule.setUpdatedAt(Instant.now());
        rule.setUsers(findUsers(request.getUserIds()));
        rule.setResources(findResources(request.getResourceIds()));

        Rule saved = ruleRepository.save(rule);
        auditService.log("CREATE_RULE", TargetType.SYSTEM, saved.getId().toString(), saved.getName(), null);
        return ruleMapper.toDetailResponse(saved);
    }

    @Transactional
    public RuleDetailResponse updateRule(UUID id, RuleUpdateRequest request) {
        Rule rule = findRule(id);
        String name = request.getName().trim();
        if (ruleRepository.existsByNameAndIdNot(name, id)) {
            throw new AppException(ErrorCode.RULE_EXISTED);
        }
        if (!Objects.equals(request.getExpiresAt(), rule.getExpiresAt())) {
            validateExpiry(request.getExpiresAt());
        }
        validateContext(request.getAllowedFrom(), request.getAllowedTo(), request.getAllowedCidrs());

        rule.setName(name);
        rule.setDescription(trimToNull(request.getDescription()));
        rule.setExpiresAt(request.getExpiresAt());
        rule.setAllowedFrom(request.getAllowedFrom());
        rule.setAllowedTo(request.getAllowedTo());
        rule.setAllowedCidrs(normalizeCidrs(request.getAllowedCidrs()));
        rule.setUpdatedAt(Instant.now());
        Rule saved = ruleRepository.save(rule);

        // Thu hẹp thời hạn / khung giờ / dải IP thì phiên đang mở không còn hợp lệ phải bị cắt
        eventPublisher.publishEvent(new AccessPolicyChangedEvent("UPDATE_RULE"));
        auditService.log("UPDATE_RULE", TargetType.SYSTEM, saved.getId().toString(), saved.getName(), null);
        return ruleMapper.toDetailResponse(saved);
    }

    @Transactional
    public void updateRuleUsers(UUID id, RuleUserAssignmentRequest request) {
        Rule rule = findRule(id);
        rule.setUsers(findUsers(request.getUserIds()));
        rule.setUpdatedAt(Instant.now());
        ruleRepository.save(rule);

        eventPublisher.publishEvent(new AccessPolicyChangedEvent("ASSIGN_USER_TO_RULE"));
        auditService.log("ASSIGN_USER_TO_RULE", TargetType.SYSTEM, rule.getId().toString(), rule.getName(), null);
    }

    @Transactional
    public void updateRuleResources(UUID id, RuleResourceAssignmentRequest request) {
        Rule rule = findRule(id);
        rule.setResources(findResources(request.getResourceIds()));
        rule.setUpdatedAt(Instant.now());
        ruleRepository.save(rule);

        eventPublisher.publishEvent(new AccessPolicyChangedEvent("ASSIGN_RESOURCE_TO_RULE"));
        auditService.log("ASSIGN_RESOURCE_TO_RULE", TargetType.SYSTEM, rule.getId().toString(), rule.getName(), null);
    }

    @Transactional
    public void toggleStatus(UUID id) {
        Rule rule = findRule(id);
        rule.setEnabled(!rule.isEnabled());
        rule.setUpdatedAt(Instant.now());
        ruleRepository.save(rule);

        String action = rule.isEnabled() ? "ENABLE_RULE" : "DISABLE_RULE";
        eventPublisher.publishEvent(new AccessPolicyChangedEvent(action));
        auditService.log(action, TargetType.SYSTEM, rule.getId().toString(), rule.getName(), null);
    }

    @Transactional
    public void deleteRule(UUID id) {
        Rule rule = findRule(id);
        String ruleName = rule.getName();

        // Gỡ user và ứng dụng khỏi rule trước (xoá dòng ở rule_users, rule_resources) để không vướng khoá ngoại
        if (rule.getUsers() != null) rule.getUsers().clear();
        if (rule.getResources() != null) rule.getResources().clear();
        ruleRepository.saveAndFlush(rule);
        ruleRepository.delete(rule);

        eventPublisher.publishEvent(new AccessPolicyChangedEvent("DELETE_RULE"));
        auditService.log("DELETE_RULE", TargetType.SYSTEM, id.toString(), ruleName, null);
    }

    /**
     * Người dùng có được mở ứng dụng từ máy có IP clientIp vào lúc này không.
     * Được phép khi có ít nhất một rule đang bật, còn hạn, chứa cả user và ứng dụng,
     * và thoả điều kiện ngữ cảnh của rule đó (khung giờ trong ngày, dải IP).
     */
    @Transactional(readOnly = true)
    public AccessDecision checkAccess(UUID userId, UUID resourceId, String clientIp) {
        List<Rule> rules = ruleRepository.findActiveRules(userId, resourceId, Instant.now());
        if (rules.isEmpty()) {
            return AccessDecision.deny("Không có rule cho phép truy cập ứng dụng này");
        }
        LocalTime now = LocalTime.now(properties.zoneId());
        String reason = null;
        for (Rule rule : rules) {
            if (!inTimeWindow(rule.getAllowedFrom(), rule.getAllowedTo(), now)) {
                reason = "Ngoài khung giờ được phép truy cập (" + rule.getAllowedFrom() + "–" + rule.getAllowedTo() + ")";
                continue;
            }
            if (!IpRange.anyContains(IpRange.parseList(rule.getAllowedCidrs()), clientIp)) {
                reason = "Máy của bạn (IP " + clientIp + ") không nằm trong dải IP được phép";
                continue;
            }
            return AccessDecision.allow();
        }
        return AccessDecision.deny(reason);
    }

    /** from > to là khung giờ qua đêm (22:00–06:00). Thiếu một trong hai: không giới hạn. */
    static boolean inTimeWindow(LocalTime from, LocalTime to, LocalTime now) {
        if (from == null || to == null) return true;
        if (from.isBefore(to)) {
            return !now.isBefore(from) && now.isBefore(to);
        }
        return !now.isBefore(from) || now.isBefore(to);
    }

    private Rule findRule(UUID id) {
        return ruleRepository.findById(id).orElseThrow(() -> new AppException(ErrorCode.RULE_NOT_FOUND));
    }

    private Set<User> findUsers(List<UUID> ids) {
        if (ids == null || ids.isEmpty()) return new HashSet<>();
        Set<User> users = new HashSet<>(userRepository.findAllById(ids));
        if (users.size() != new HashSet<>(ids).size()) throw new AppException(ErrorCode.USER_NOT_FOUND);
        return users;
    }

    private Set<Resource> findResources(List<UUID> ids) {
        if (ids == null || ids.isEmpty()) return new HashSet<>();
        Set<Resource> resources = new HashSet<>(resourceRepository.findAllById(ids));
        if (resources.size() != new HashSet<>(ids).size()) throw new AppException(ErrorCode.APP_NOT_FOUND);
        return resources;
    }

    private static void validateExpiry(Instant expiresAt) {
        if (expiresAt != null && expiresAt.isBefore(Instant.now())) {
            throw new AppException(ErrorCode.RULE_INVALID_EXPIRY);
        }
    }

    private static void validateContext(LocalTime from, LocalTime to, String cidrs) {
        if ((from == null) != (to == null) || (from != null && from.equals(to))) {
            throw new AppException(ErrorCode.RULE_INVALID_TIME_WINDOW);
        }
        try {
            IpRange.parseList(cidrs);
        } catch (IllegalArgumentException e) {
            throw new AppException(ErrorCode.RULE_INVALID_CIDR);
        }
    }

    private static String normalizeCidrs(String cidrs) {
        if (cidrs == null || cidrs.isBlank()) return null;
        return String.join(", ", cidrs.trim().split("[,;\\s]+"));
    }

    private static String trimToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
