package com.example.ztna_server.controller;

import com.example.ztna_server.dto.response.ApiResponse;
import com.example.ztna_server.dto.response.session.ActiveSessionResponse;
import com.example.ztna_server.service.SessionAdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/sessions")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class SessionController {

    private final SessionAdminService sessionAdminService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<ActiveSessionResponse>>> getActiveSessions() {
        return ResponseEntity.ok(
                ApiResponse.<List<ActiveSessionResponse>>builder()
                        .data(sessionAdminService.getActiveSessions())
                        .build()
        );
    }

    @DeleteMapping("/{streamId}")
    public ResponseEntity<ApiResponse<Void>> terminate(@PathVariable String streamId) {
        sessionAdminService.terminate(streamId);
        return ResponseEntity.ok(ApiResponse.<Void>builder().build());
    }
}
