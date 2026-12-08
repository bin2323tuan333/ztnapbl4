package com.example.ztna_server.service;

import com.example.ztna_server.entity.User;
import com.example.ztna_server.event.AccessPolicyChangedEvent;
import com.example.ztna_server.protocol.frames.CloseFrame;
import com.example.ztna_server.protocol.frames.ResourceResFrame;
import com.example.ztna_server.repository.ResourceRepository;
import com.example.ztna_server.repository.UserRepository;
import com.example.ztna_server.runtime.connection.agent.AccessTicketRegistry;
import com.example.ztna_server.runtime.connection.agent.PendingConnect;
import com.example.ztna_server.runtime.connection.agent.PendingConnectRegistry;
import com.example.ztna_server.runtime.connection.connector.ConnectorConnection;
import com.example.ztna_server.runtime.connection.connector.ConnectorConnectionRegistry;
import com.example.ztna_server.runtime.session.SessionContext;
import com.example.ztna_server.runtime.session.SessionManager;
import com.example.ztna_server.runtime.session.SessionState;
import io.netty.buffer.Unpooled;
import io.netty.channel.Channel;
import io.netty.handler.codec.http.websocketx.BinaryWebSocketFrame;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Vòng đời của phiên (stream): mở khi Connector xác nhận CONNECT, đóng khi một bên gửi CLOSE,
 * khi Agent/Connector mất kết nối, khi admin ngắt tay, hoặc khi kiểm lại thấy người dùng không còn quyền.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SessionLifecycleService {
    private final ConnectorConnectionRegistry connectorConnectionRegistry;
    private final PendingConnectRegistry pendingConnectRegistry;
    private final AccessTicketRegistry accessTicketRegistry;
    private final SessionManager sessionManager;
    private final UserRepository userRepository;
    private final ResourceRepository resourceRepository;
    private final RuleService ruleService;

    public boolean openSession(String streamId) {
        PendingConnect c = pendingConnectRegistry.remove(streamId);
        if (c == null) {
            return false;
        }

        ConnectorConnection connectorConnection = connectorConnectionRegistry.getByConnectorId(c.getConnectorId());
        Channel agentChannel = c.getAgentChannel();
        if (agentChannel == null || !agentChannel.isActive()) {
            // Agent đã mất kết nối trong lúc chờ: báo connector đóng TCP vừa mở
            if (connectorConnection != null) sendClose(connectorConnection.getChannel(), streamId);
            return false;
        }
        if (connectorConnection == null || !connectorConnection.isActive()) {
            sendResourceFail(agentChannel, c.getRequestId(), "Connector offline");
            return false;
        }

        User user = userRepository.findById(UUID.fromString(c.getUserId())).orElse(null);
        if (user == null || !Boolean.TRUE.equals(user.getEnabled())) {
            sendResourceFail(agentChannel, c.getRequestId(), "Tài khoản đã bị khóa");
            sendClose(connectorConnection.getChannel(), streamId);
            return false;
        }

        SessionContext session = SessionContext.builder()
                .streamId(streamId)
                .userId(c.getUserId())
                .connectorId(c.getConnectorId())
                .resourceId(c.getResourceId())
                .agentChannel(agentChannel)
                .connectorChannel(connectorConnection.getChannel())
                .clientIp(c.getClientIp())
                .state(SessionState.ACTIVE)
                .build();
        sessionManager.add(session);

        agentChannel.writeAndFlush(new BinaryWebSocketFrame(Unpooled.wrappedBuffer(
                new ResourceResFrame(c.getRequestId(), streamId, ResourceResFrame.STATUS_OK, "").encode()
        ))).addListener(f -> {
            if (!f.isSuccess()) {
                closeSession(streamId, "Không gửi được phản hồi tới Agent");
            }
        });

        log.info("[Lifecycle] Mở phiên stream={}, user={}, app={}, ip={}", streamId, user.getUsername(), c.getResourceId(), c.getClientIp());
        return true;
    }

    /**
     * Đóng stream theo yêu cầu của một bên (Agent hoặc Connector gửi CLOSE).
     * Chỉ chấp nhận khi stream thuộc đúng kênh gửi, để không ai đóng được phiên của người khác.
     */
    public void closeSessionFrom(Channel sender, String streamId, String reason) {
        SessionContext session = sessionManager.get(streamId);
        if (session == null) {
            return;
        }
        if (sender != session.getAgentChannel() && sender != session.getConnectorChannel()) {
            log.warn("[Lifecycle] Bỏ qua CLOSE: stream={} không thuộc kênh gửi", streamId);
            return;
        }
        closeSession(streamId, reason);
    }

    /** Đóng phiên và báo cả hai phía. Trả false nếu phiên không còn (đã đóng trước đó). */
    public boolean closeSession(String streamId, String reason) {
        SessionContext session = sessionManager.get(streamId);
        if (session == null) {
            return false;
        }
        // Xoá khỏi SessionManager trước: từ lúc này RelayEngine không chuyển tiếp DATA của stream này nữa
        if (!sessionManager.closeSession(streamId, reason)) {
            return false;
        }
        log.info("[Lifecycle] Đóng phiên stream={}, lý do={}", streamId, reason);
        sendClose(session.getAgentChannel(), streamId);
        sendClose(session.getConnectorChannel(), streamId);
        return true;
    }

    public List<SessionContext> getActiveSessions() {
        return sessionManager.getAll();
    }

    // ─────────── Xác minh liên tục (Zero Trust) ───────────

    /** Admin vừa đổi rule / user / ứng dụng / connector: kiểm lại ngay sau khi DB đã commit. */
    @TransactionalEventListener(fallbackExecution = true)
    public void onAccessPolicyChanged(AccessPolicyChangedEvent event) {
        revalidateSessions(event.reason());
    }

    /** Kiểm định kỳ: bắt các trường hợp đổi theo thời gian (rule hết hạn, ra ngoài khung giờ) và dọn vé hết hạn. */
    @Scheduled(fixedDelayString = "15000", initialDelayString = "15000")
    public void revalidatePeriodically() {
        accessTicketRegistry.removeExpired();
        revalidateSessions("kiểm tra định kỳ");
    }

    /**
     * Đóng mọi phiên đang mở mà người dùng không còn quyền: tài khoản bị khoá/xoá, ứng dụng/connector bị tắt/xoá,
     * hoặc không còn rule nào cho phép (rule bị tắt, xoá, hết hạn, ngoài khung giờ, IP không còn hợp lệ).
     */
    public void revalidateSessions(String trigger) {
        List<SessionContext> sessions = sessionManager.getAll();
        if (sessions.isEmpty()) return;

        Map<String, String> decisionCache = new HashMap<>();
        int closed = 0;
        for (SessionContext s : sessions) {
            String key = s.getUserId() + "|" + s.getResourceId() + "|" + s.getClientIp();
            String denyReason = decisionCache.computeIfAbsent(key,
                    k -> {
                        String r = checkAccess(s.getUserId(), s.getResourceId(), s.getClientIp());
                        return r == null ? "" : r;
                    });
            if (!denyReason.isEmpty()) {
                log.warn("[Lifecycle] Thu hồi phiên stream={}, user={}, resource={}: {} (do {})",
                        s.getStreamId(), s.getUserId(), s.getResourceId(), denyReason, trigger);
                if (closeSession(s.getStreamId(), "REVOKED: " + denyReason)) closed++;
            }
        }
        if (closed > 0) {
            log.info("[Lifecycle] Đã đóng {} phiên không còn hợp lệ (do {})", closed, trigger);
        }
    }

    /** null nếu còn quyền, ngược lại là lý do bị thu hồi. Lỗi khi kiểm thì coi như mất quyền (fail-closed). */
    private String checkAccess(String userIdStr, String resourceIdStr, String clientIp) {
        try {
            UUID userId = UUID.fromString(userIdStr);
            UUID resourceId = UUID.fromString(resourceIdStr);

            User user = userRepository.findById(userId).orElse(null);
            if (user == null || !Boolean.TRUE.equals(user.getEnabled())) {
                return "tài khoản đã bị khoá hoặc xoá";
            }
            if (!resourceRepository.existsByIdAndEnabledTrueAndConnectorEnabledTrue(resourceId)) {
                return "ứng dụng hoặc connector đã bị tắt hoặc xoá";
            }
            RuleService.AccessDecision decision = ruleService.checkAccess(userId, resourceId, clientIp);
            return decision.allowed() ? null : decision.reason();
        } catch (Exception e) {
            log.error("[Lifecycle] Lỗi khi kiểm lại quyền user={}, resource={}", userIdStr, resourceIdStr, e);
            return "lỗi khi kiểm tra quyền";
        }
    }

    /** Kênh Agent đóng: huỷ mọi yêu cầu đang chờ và đóng mọi phiên đi qua kênh đó (của mọi người dùng trên Agent). */
    public void onAgentChannelClosed(Channel agentChannel) {
        for (PendingConnect pending : pendingConnectRegistry.getAll()) {
            if (pending.getAgentChannel() == agentChannel) {
                pendingConnectRegistry.remove(pending.getStreamId());
            }
        }
        sessionManager.getAll().stream()
                .filter(s -> s.getAgentChannel() == agentChannel)
                .forEach(s -> closeSession(s.getStreamId(), "AGENT_DISCONNECTED"));
    }

    /** Connector mất kết nối: báo lỗi cho các yêu cầu đang chờ và đóng mọi phiên của connector. */
    public void onConnectorDisconnect(String connectorId) {
        for (PendingConnect pending : pendingConnectRegistry.removeByConnectorId(connectorId)) {
            sendResourceFail(pending.getAgentChannel(), pending.getRequestId(), "Connector đã mất kết nối");
        }
        for (SessionContext session : sessionManager.getByConnectorId(connectorId)) {
            closeSession(session.getStreamId(), "CONNECTOR_DISCONNECTED");
        }
    }

    private void sendClose(Channel channel, String streamId) {
        if (channel == null || !channel.isActive()) {
            return;
        }
        CloseFrame frame = new CloseFrame();
        frame.setStreamId(streamId);
        channel.writeAndFlush(new BinaryWebSocketFrame(Unpooled.wrappedBuffer(frame.encode())));
    }

    private void sendResourceFail(Channel channel, String requestId, String reason) {
        if (channel == null || !channel.isActive()) {
            return;
        }
        ResourceResFrame response = new ResourceResFrame(requestId, "", ResourceResFrame.STATUS_ERROR, reason);
        channel.writeAndFlush(new BinaryWebSocketFrame(Unpooled.wrappedBuffer(response.encode())));
    }
}
