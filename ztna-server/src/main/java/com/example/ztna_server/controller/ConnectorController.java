package com.example.ztna_server.controller;

import com.example.ztna_server.dto.request.connector.ConnectorCreationRequest;
import com.example.ztna_server.dto.request.connector.ConnectorUpdateRequest;
import com.example.ztna_server.dto.response.ApiResponse;
import com.example.ztna_server.dto.response.connector.ConnectorDetailResponse;
import com.example.ztna_server.dto.response.connector.ConnectorNameResponse;
import com.example.ztna_server.dto.response.connector.ConnectorSummaryResponse;
import com.example.ztna_server.service.ConnectorService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/connectors")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class ConnectorController {

    private final ConnectorService connectorService;

    @GetMapping("/names")
    public ResponseEntity<ApiResponse<List<ConnectorNameResponse>>> getConnectorNames() {
        return ResponseEntity.ok(
                ApiResponse.<List<ConnectorNameResponse>>builder()
                        .data(connectorService.getConnectorsName())
                        .build()
        );
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<ConnectorSummaryResponse>>> getAllConnectors() {
        return ResponseEntity.ok(
                ApiResponse.<List<ConnectorSummaryResponse>>builder()
                        .data(connectorService.getAllConnectors())
                        .build()
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ConnectorDetailResponse>> getConnectorById(@PathVariable UUID id) {
        return ResponseEntity.ok(
                ApiResponse.<ConnectorDetailResponse>builder()
                        .data(connectorService.getConnectorById(id))
                        .build()
        );
    }

    @PostMapping
    public ResponseEntity<ApiResponse<ConnectorDetailResponse>> createConnector(@Valid @RequestBody ConnectorCreationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(
                        ApiResponse.<ConnectorDetailResponse>builder()
                                .data(connectorService.createConnector(request))
                                .build()
                );
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<ConnectorDetailResponse>> updateConnector(
            @PathVariable UUID id,
            @Valid @RequestBody ConnectorUpdateRequest request) {
        return ResponseEntity.ok(
                ApiResponse.<ConnectorDetailResponse>builder()
                        .data(connectorService.updateConnector(id, request))
                        .build()
        );
    }

    @PatchMapping("/{id}/toggle")
    public ResponseEntity<ApiResponse<ConnectorDetailResponse>> toggleConnectorStatus(@PathVariable UUID id) {
        return ResponseEntity.ok(
                ApiResponse.<ConnectorDetailResponse>builder()
                        .data(connectorService.toggleStatus(id))
                        .build()
        );
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteConnector(@PathVariable UUID id) {
        connectorService.deleteConnector(id);
        return ResponseEntity.ok(
                ApiResponse.<Void>builder()
                        .build()
        );
    }
}