package com.example.ztna_server.dto.response.connector;

import lombok.*;
import java.time.Instant;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConnectorSummaryResponse {
    private UUID id;
    private String name;
    private boolean enabled;
    /** Connector đang giữ kết nối WebSocket tới server */
    private boolean online;
    private Instant connectedSince;
    private String remoteIp;
    private Instant createdAt;
}