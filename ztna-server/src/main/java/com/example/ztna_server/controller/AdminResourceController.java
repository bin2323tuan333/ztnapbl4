package com.example.ztna_server.controller;

import com.example.ztna_server.dto.request.ResourceRequest;
import com.example.ztna_server.dto.response.ApiResponse;
import com.example.ztna_server.dto.response.resource.AdminResourceDetailResponse;
import com.example.ztna_server.dto.response.resource.AdminResourceSummaryResponse;
import com.example.ztna_server.service.AdminResourceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/resources")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminResourceController {

    private final AdminResourceService adminResourceService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<AdminResourceSummaryResponse>>> getResources() {
        return ResponseEntity.ok(
                ApiResponse.<List<AdminResourceSummaryResponse>>builder()
                        .data(adminResourceService.getResources())
                        .build()
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<AdminResourceDetailResponse>> getResource(@PathVariable UUID id) {
        return ResponseEntity.ok(
                ApiResponse.<AdminResourceDetailResponse>builder()
                        .data(adminResourceService.getResource(id))
                        .build()
        );
    }

    @PostMapping
    public ResponseEntity<ApiResponse<AdminResourceDetailResponse>> createResource(@Valid @RequestBody ResourceRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(
                        ApiResponse.<AdminResourceDetailResponse>builder()
                                .data(adminResourceService.createResource(request))
                                .build()
                );
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<AdminResourceDetailResponse>> updateResource(@PathVariable UUID id,
                                                                                   @Valid @RequestBody ResourceRequest request) {
        return ResponseEntity.ok(
                ApiResponse.<AdminResourceDetailResponse>builder()
                        .data(adminResourceService.updateResource(id, request))
                        .build()
        );
    }

    @PatchMapping("/{id}/disable")
    public ResponseEntity<ApiResponse<AdminResourceDetailResponse>> disableResource(@PathVariable UUID id) {
        return ResponseEntity.ok(
                ApiResponse.<AdminResourceDetailResponse>builder()
                        .data(adminResourceService.setEnabled(id, false))
                        .build()
        );
    }

    @PatchMapping("/{id}/enable")
    public ResponseEntity<ApiResponse<AdminResourceDetailResponse>> enableResource(@PathVariable UUID id) {
        return ResponseEntity.ok(
                ApiResponse.<AdminResourceDetailResponse>builder()
                        .data(adminResourceService.setEnabled(id, true))
                        .build()
        );
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteResource(@PathVariable UUID id) {
        adminResourceService.deleteResource(id);
        return ResponseEntity.ok(
                ApiResponse.<Void>builder()
                        .build()
        );
    }
}
