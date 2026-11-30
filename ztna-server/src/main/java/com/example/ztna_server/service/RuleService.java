package com.example.ztna_server.service;

import com.example.ztna_server.dto.request.rule.RuleCreationRequest;
import com.example.ztna_server.dto.request.rule.RuleResourceAssignmentRequest;
import com.example.ztna_server.dto.request.rule.RuleUserAssignmentRequest;
import com.example.ztna_server.dto.response.rule.RuleDetailResponse;
import com.example.ztna_server.dto.response.rule.RuleSummaryResponse;
import com.example.ztna_server.entity.Resource;
import com.example.ztna_server.entity.Rule;
import com.example.ztna_server.entity.User;
import com.example.ztna_server.enums.TargetType;
import com.example.ztna_server.exception.ErrorCode;
import com.example.ztna_server.mapper.RuleMapper;
import com.example.ztna_server.repository.ResourceRepository;
import com.example.ztna_server.repository.RuleRepository;
import com.example.ztna_server.repository.UserRepository;
import com.example.ztna_server.exception.AppException;
import com.example.ztna_server.event.AccessPolicyChangedEvent;
import org.springframework.context.ApplicationEventPublisher;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RuleService {

    private final RuleRepository ruleRepository;
    private final UserRepository userRepository;
    private final ResourceRepository resourceRepository;
    private final RuleMapper ruleMapper;
    private final AuditService auditService;   
    private final ApplicationEventPublisher eventPublisher;   // báo thay đổi quyền để đóng phiên không còn hợp lệ

    @Transactional(readOnly = true)
    public List<RuleSummaryResponse> getAllRules() {
        return ruleRepository.findAll().stream()
                .map(ruleMapper::toSummaryResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public RuleDetailResponse getRuleDetail(UUID id) {
        Rule rule = ruleRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.RULE_NOT_FOUND));
        return ruleMapper.toDetailResponse(rule);
    }

    @Transactional
    public RuleDetailResponse createRule(RuleCreationRequest request) {
        // Tên được lưu sau khi trim, nên phải kiểm trùng bằng tên đã trim (tránh lọt xuống ràng buộc unique của DB -> 500)
        if (ruleRepository.existsByName(request.getName().trim())) {
            throw new AppException(ErrorCode.RULE_EXISTED);
        }

        // Validate: Ngày hết hạn (nếu có) phải ở tương lai
        if (request.getExpiresAt() != null && request.getExpiresAt().isBefore(Instant.now())) {
            throw new AppException(ErrorCode.RULE_INVALID_EXPIRY);
        }

        Rule rule = ruleMapper.toEntity(request);

        rule.setName(request.getName().trim());
        rule.setDescription(request.getDescription() != null ? request.getDescription().trim() : null);
        rule.setEnabled(request.getEnabled() != null ? request.getEnabled() : true);

        rule.setExpiresAt(request.getExpiresAt());

        rule.setCreatedAt(Instant.now());
        rule.setUpdatedAt(Instant.now());

        if (request.getUserIds() != null && !request.getUserIds().isEmpty()) {
            Set<User> foundUsers = new HashSet<>(userRepository.findAllById(request.getUserIds()));
            if (foundUsers.size() != request.getUserIds().size()) {
                throw new AppException(ErrorCode.USER_NOT_FOUND);
            }
            rule.setUsers(foundUsers);
        } else {
            rule.setUsers(new HashSet<>());
        }

        if (request.getResourceIds() != null && !request.getResourceIds().isEmpty()) {
            Set<Resource> foundResources = new HashSet<>(resourceRepository.findAllById(request.getResourceIds()));
            if (foundResources.size() != request.getResourceIds().size()) {
                throw new AppException(ErrorCode.USER_NOT_FOUND);
            }
            rule.setResources(foundResources);
        } else {
            rule.setResources(new HashSet<>());
        }

        Rule saved = ruleRepository.save(rule);

        auditService.log(
                "CREATE_RULE",
                TargetType.SYSTEM,
                saved.getId().toString(),
                saved.getName(),
                null
        );

        return ruleMapper.toDetailResponse(saved);
    }

    @Transactional
    public void updateRuleUsers(UUID id, RuleUserAssignmentRequest request) {
        Rule rule = ruleRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.RULE_NOT_FOUND));

        Set<User> newUsers = (request.getUserIds() == null || request.getUserIds().isEmpty())
                ? new HashSet<>()
                : new HashSet<>(userRepository.findAllById(request.getUserIds()));

        rule.setUsers(newUsers);
        rule.setUpdatedAt(Instant.now());
        ruleRepository.save(rule);

        // Audit log
        eventPublisher.publishEvent(new AccessPolicyChangedEvent("ASSIGN_USER_TO_RULE"));
        auditService.log(
                "ASSIGN_USER_TO_RULE",
                TargetType.SYSTEM,
                rule.getId().toString(),
                rule.getName(),
                null
        );
    }

    @Transactional
    public void updateRuleResources(UUID id, RuleResourceAssignmentRequest request) {
        Rule rule = ruleRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.RULE_NOT_FOUND));

        Set<Resource> newResources = (request.getResourceIds() == null || request.getResourceIds().isEmpty())
                ? new HashSet<>()
                : new HashSet<>(resourceRepository.findAllById(request.getResourceIds()));

        rule.setResources(newResources);
        rule.setUpdatedAt(Instant.now());
        ruleRepository.save(rule);

        // Audit log
        eventPublisher.publishEvent(new AccessPolicyChangedEvent("ASSIGN_RESOURCE_TO_RULE"));
        auditService.log(
                "ASSIGN_RESOURCE_TO_RULE",
                TargetType.SYSTEM,
                rule.getId().toString(),
                rule.getName(),
                null
        );
    }

    @Transactional
    public void toggleStatus(UUID id) {
        Rule rule = ruleRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.RULE_NOT_FOUND));

        rule.setEnabled(!rule.isEnabled());
        rule.setUpdatedAt(Instant.now());
        ruleRepository.save(rule);

        eventPublisher.publishEvent(new AccessPolicyChangedEvent(rule.isEnabled() ? "ENABLE_RULE" : "DISABLE_RULE"));
        // Audit log
        auditService.log(
                rule.isEnabled() ? "ENABLE_RULE" : "DISABLE_RULE",
                TargetType.SYSTEM,
                rule.getId().toString(),
                rule.getName(),
                null
        );
    }

    @Transactional
    public void deleteRule(UUID id) {
        Rule rule = ruleRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.RULE_NOT_FOUND));

        String ruleName = rule.getName();

        // Gỡ hết user và app khỏi rule trước (xóa các dòng trong rule_users, rule_resources),
        // rồi mới xóa rule, để không bị lỗi khóa ngoại.
        if (rule.getUsers() != null) rule.getUsers().clear();
        if (rule.getResources() != null) rule.getResources().clear();
        ruleRepository.saveAndFlush(rule);
        ruleRepository.delete(rule);

        // Audit log
        eventPublisher.publishEvent(new AccessPolicyChangedEvent("DELETE_RULE"));
        auditService.log(
                "DELETE_RULE",
                TargetType.SYSTEM,
                id.toString(),
                ruleName,
                null
        );
    }

    public boolean hasAccess(UUID userId, UUID resourceId) {

        return ruleRepository.hasAccess(
                userId,
                resourceId,
                Instant.now()
        );
    }
}