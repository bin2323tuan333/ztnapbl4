package com.example.ztna_server.dto.response.session;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/** Một phiên đang mở, hiển thị ở trang "Phiên đang hoạt động". */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ActiveSessionResponse {
    private String streamId;
    private String userId;
    private String username;
    private String fullName;
    private String resourceId;
    private String resourceName;
    private String connectorName;
    private String clientIp;
    private Instant openedAt;
    private long bytesToApp;
    private long bytesFromApp;
}
