package com.example.ztna_server.controller;

import com.example.ztna_server.dto.response.ApiResponse;
import com.example.ztna_server.dto.response.resource.ResourceResponse;
import com.example.ztna_server.service.ResourceService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@PreAuthorize("hasRole('USER')")
public class ResourceController {
    private final ResourceService resourceService;

    @GetMapping("/myresources")
    public ResponseEntity<ApiResponse<List<ResourceResponse>>> getMyResources(@AuthenticationPrincipal String userIdStr) {
        if (userIdStr == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(
                            ApiResponse.<List<ResourceResponse>>builder()
                                    .message("Unauthorized")
                                    .build()
                    );
        }
        UUID userId = UUID.fromString(userIdStr);
        List<ResourceResponse> resources = resourceService.getResourcesByUserId(userId);
        return ResponseEntity.ok(
                ApiResponse.<List<ResourceResponse>>builder()
                        .data(resources)
                        .build()
        );
    }
}