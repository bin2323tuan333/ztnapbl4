package com.example.ztna_server.controller;

import com.example.ztna_server.dto.request.rule.RuleCreationRequest;
import com.example.ztna_server.dto.request.rule.RuleResourceAssignmentRequest;
import com.example.ztna_server.dto.request.rule.RuleUpdateRequest;
import com.example.ztna_server.dto.request.rule.RuleUserAssignmentRequest;
import com.example.ztna_server.dto.response.ApiResponse;
import com.example.ztna_server.dto.response.rule.RuleDetailResponse;
import com.example.ztna_server.dto.response.rule.RuleSummaryResponse;
import com.example.ztna_server.service.RuleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/rules")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class RuleController {

    private final RuleService ruleService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<RuleSummaryResponse>>> getAllRules() {
        return ResponseEntity.ok(
                ApiResponse.<List<RuleSummaryResponse>>builder()
                        .data(ruleService.getAllRules())
                        .build()
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<RuleDetailResponse>> getRuleDetail(@PathVariable UUID id) {
        return ResponseEntity.ok(
                ApiResponse.<RuleDetailResponse>builder()
                        .data(ruleService.getRuleDetail(id))
                        .build()
        );
    }

    @PostMapping
    public ResponseEntity<ApiResponse<RuleDetailResponse>> createRule(@Valid @RequestBody RuleCreationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(
                        ApiResponse.<RuleDetailResponse>builder()
                                .data(ruleService.createRule(request))
                                .build()
                );
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<RuleDetailResponse>> updateRule(
            @PathVariable UUID id,
            @Valid @RequestBody RuleUpdateRequest request) {
        return ResponseEntity.ok(
                ApiResponse.<RuleDetailResponse>builder()
                        .data(ruleService.updateRule(id, request))
                        .build()
        );
    }

    @PutMapping("/{id}/users")
    public ResponseEntity<ApiResponse<Void>> updateUsers(
            @PathVariable UUID id,
            @RequestBody RuleUserAssignmentRequest request) {
        ruleService.updateRuleUsers(id, request);
        return ResponseEntity.ok(
                ApiResponse.<Void>builder()
                        .build()
        );
    }

    @PutMapping("/{id}/resources")
    public ResponseEntity<ApiResponse<Void>> updateResources(
            @PathVariable UUID id,
            @RequestBody RuleResourceAssignmentRequest request) {
        ruleService.updateRuleResources(id, request);
        return ResponseEntity.ok(
                ApiResponse.<Void>builder()
                        .build()
        );
    }

    @PatchMapping("/{id}/toggle")
    public ResponseEntity<ApiResponse<Void>> toggleStatus(@PathVariable UUID id) {
        ruleService.toggleStatus(id);
        return ResponseEntity.ok(
                ApiResponse.<Void>builder()
                        .build()
        );
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteRule(@PathVariable UUID id) {
        ruleService.deleteRule(id);
        return ResponseEntity.ok(
                ApiResponse.<Void>builder()
                        .build()
        );
    }
}