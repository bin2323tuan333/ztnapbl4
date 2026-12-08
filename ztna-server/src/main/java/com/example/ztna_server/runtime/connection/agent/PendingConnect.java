package com.example.ztna_server.runtime.connection.agent;

import io.netty.channel.Channel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Yêu cầu mở stream đã gửi CONNECT tới Connector, đang chờ CONNECT_ACK. */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class PendingConnect {
    private String requestId;
    private String streamId;
    private String userId;
    private String connectorId;
    private String resourceId;
    private String clientIp;
    /** Kênh Agent đã gửi RESOURCE_ACCESS (nhiều người dùng có thể dùng chung một Agent nên lưu trực tiếp). */
    private Channel agentChannel;
}
