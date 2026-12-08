package com.example.ztna_server.netty;

import com.example.ztna_server.entity.Connector;
import com.example.ztna_server.entity.Resource;
import com.example.ztna_server.entity.User;
import com.example.ztna_server.enums.Decision;
import com.example.ztna_server.protocol.FrameType;
import com.example.ztna_server.protocol.frames.CloseFrame;
import com.example.ztna_server.protocol.frames.ConnectFrame;
import com.example.ztna_server.protocol.frames.DataFrame;
import com.example.ztna_server.protocol.frames.HttpAccessFrame;
import com.example.ztna_server.protocol.frames.HttpResFrame;
import com.example.ztna_server.protocol.frames.ResourceAccessFrame;
import com.example.ztna_server.protocol.frames.ResourceResFrame;
import com.example.ztna_server.repository.ConnectorRepository;
import com.example.ztna_server.repository.ResourceRepository;
import com.example.ztna_server.repository.UserRepository;
import com.example.ztna_server.runtime.connection.agent.AccessTicketRegistry;
import com.example.ztna_server.runtime.connection.agent.PendingConnect;
import com.example.ztna_server.runtime.connection.agent.PendingConnectRegistry;
import com.example.ztna_server.runtime.connection.connector.ConnectorConnection;
import com.example.ztna_server.runtime.connection.connector.ConnectorConnectionRegistry;
import com.example.ztna_server.runtime.relay.RelayEngine;
import com.example.ztna_server.runtime.routing.RouteTarget;
import com.example.ztna_server.runtime.routing.RoutingRegistry;
import com.example.ztna_server.service.AccessLogService;
import com.example.ztna_server.service.JwtService;
import com.example.ztna_server.service.RuleService;
import com.example.ztna_server.service.SessionLifecycleService;
import io.jsonwebtoken.ExpiredJwtException;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.handler.codec.http.websocketx.BinaryWebSocketFrame;
import io.netty.handler.codec.http.websocketx.CloseWebSocketFrame;
import io.netty.handler.codec.http.websocketx.PingWebSocketFrame;
import io.netty.handler.codec.http.websocketx.PongWebSocketFrame;
import io.netty.handler.codec.http.websocketx.WebSocketFrame;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

import java.net.InetSocketAddress;
import java.util.UUID;

/**
 * Xử lý kết nối WebSocket từ Agent (cổng 9443, /app). Luồng mở một ứng dụng:
 * <ol>
 *   <li>HTTP_ACCESS (JWT + appId): xác thực JWT, kiểm user còn bật, kiểm rule (kèm khung giờ, dải IP),
 *       kiểm connector online, rồi cấp vé truy cập. Agent mở cổng local.</li>
 *   <li>RESOURCE_ACCESS (vé + appId), mỗi kết nối TCP vào cổng local gửi một lần: kiểm vé và kiểm quyền lại,
 *       gửi CONNECT tới Connector. Khi Connector trả CONNECT_ACK thì phiên được mở (SessionLifecycleService).</li>
 *   <li>DATA / CLOSE: chuyển tiếp qua RelayEngine, chỉ chấp nhận từ đúng kênh sở hữu stream.</li>
 * </ol>
 * Mọi lần từ chối đều ghi nhật ký truy cập với quyết định DENY và lý do.
 */
@Slf4j
@Component
@Scope("prototype")
@RequiredArgsConstructor
public class AgentWsHandler extends SimpleChannelInboundHandler<WebSocketFrame> {
    private static final String SESSION_EXPIRED = "Phiên đăng nhập đã hết, hãy đăng nhập lại.";

    private final JwtService jwtService;
    private final SessionLifecycleService sessionLifecycleService;
    private final AccessLogService accessLogService;
    private final UserRepository userRepository;
    private final ResourceRepository resourceRepository;
    private final ConnectorRepository connectorRepository;
    private final RoutingRegistry routingRegistry;
    private final ConnectorConnectionRegistry connectorConnectionRegistry;
    private final PendingConnectRegistry pendingConnectRegistry;
    private final RuleService ruleService;
    private final RelayEngine relayEngine;
    private final AccessTicketRegistry accessTicketRegistry;

    @Override
    protected void channelRead0(ChannelHandlerContext ctx, WebSocketFrame frame) {
        if (frame instanceof PingWebSocketFrame ping) {
            ctx.writeAndFlush(new PongWebSocketFrame(ping.content().retain()));
            return;
        }
        if (frame instanceof CloseWebSocketFrame) {
            ctx.close();
            return;
        }
        if (!(frame instanceof BinaryWebSocketFrame bin)) return;

        ByteBuf buf = bin.content();
        if (!buf.isReadable()) return;

        byte type = buf.getByte(buf.readerIndex());
        byte[] data = ByteBufUtil.getBytes(buf);
        try {
            switch (type) {
                case FrameType.HTTP_ACCESS -> handleHttpAccess(ctx, data);
                case FrameType.RESOURCE_ACCESS -> handleResourceAccess(ctx, data);
                case FrameType.DATA -> handleData(ctx, data);
                case FrameType.CLOSE -> handleClose(ctx, data);
                default -> log.warn("[Agent] Frame không hỗ trợ: 0x{}", String.format("%02X", type));
            }
        } catch (Exception e) {
            log.error("[Agent] Lỗi xử lý frame 0x{}", String.format("%02X", type), e);
        }
    }

    private void handleHttpAccess(ChannelHandlerContext ctx, byte[] data) {
        HttpAccessFrame req = new HttpAccessFrame();
        req.decode(data);

        String reqId = req.getRequestId();
        String resourceId = req.getAppId();
        String jwt = req.getJwt();
        String ip = clientIp(ctx.channel());
        if (isBlank(reqId) || isBlank(resourceId) || isBlank(jwt)) {
            sendHttpFail(ctx, reqId, HttpResFrame.STATUS_AUTH_FAILED, "Yêu cầu không hợp lệ");
            return;
        }

        UUID userId;
        try {
            // Chỉ nhận access token (claim typ=access); refresh token bị từ chối
            userId = UUID.fromString(jwtService.parseAccessClaims(jwt).getSubject());
        } catch (ExpiredJwtException e) {
            UUID expiredUid = parseUuid(e.getClaims().getSubject());
            User user = expiredUid == null ? null : userRepository.findById(expiredUid).orElse(null);
            logDeny(expiredUid, ip, user, resourceId, null, null, "JWT hết hạn");
            sendHttpFail(ctx, reqId, HttpResFrame.STATUS_AUTH_FAILED, SESSION_EXPIRED);
            return;
        } catch (Exception e) {
            logDeny(null, ip, null, resourceId, null, null, "JWT không hợp lệ");
            sendHttpFail(ctx, reqId, HttpResFrame.STATUS_AUTH_FAILED, SESSION_EXPIRED);
            return;
        }

        User user = userRepository.findById(userId).orElse(null);
        if (user == null || !Boolean.TRUE.equals(user.getEnabled())) {
            logDeny(userId, ip, user, resourceId, null, null, "User không tồn tại hoặc đã bị khóa");
            sendHttpFail(ctx, reqId, HttpResFrame.STATUS_AUTH_FAILED, "User không tồn tại hoặc đã bị khóa");
            return;
        }

        // Ứng dụng đang tắt (hoặc connector của nó đang tắt) thì không có trong bảng định tuyến
        RouteTarget target = routingRegistry.getByResourceId(resourceId);
        Resource resource = target == null ? null : resourceRepository.findById(UUID.fromString(target.resourceId())).orElse(null);
        Connector connector = target == null ? null : connectorRepository.findById(UUID.fromString(target.connectorId())).orElse(null);
        if (resource == null || connector == null) {
            logDeny(userId, ip, user, resourceId, resource, connector, "Ứng dụng không tồn tại hoặc đang tắt");
            sendHttpFail(ctx, reqId, HttpResFrame.STATUS_APP_NOT_FOUND, "Ứng dụng đang tạm dừng hoạt động.");
            return;
        }

        // Kiểm quyền trước trạng thái connector, để người không có quyền không biết connector online hay không
        RuleService.AccessDecision decision = ruleService.checkAccess(userId, resource.getId(), ip);
        if (!decision.allowed()) {
            logDeny(userId, ip, user, resourceId, resource, connector, decision.reason());
            sendHttpFail(ctx, reqId, HttpResFrame.STATUS_FORBIDDEN, decision.reason());
            return;
        }

        if (!connectorConnectionRegistry.isOnline(target.connectorId())) {
            logDeny(userId, ip, user, resourceId, resource, connector, "Connector đang không hoạt động");
            sendHttpFail(ctx, reqId, HttpResFrame.STATUS_CONNECTOR_OFFLINE, "Connector không hoạt động.");
            return;
        }

        // Vé gắn với đúng người dùng + ứng dụng + kênh Agent này; Agent gửi lại vé trong mỗi RESOURCE_ACCESS
        AccessTicketRegistry.AccessTicket ticket = accessTicketRegistry.issue(userId.toString(), resource.getId().toString(), ctx.channel());
        log.info("[Agent] HTTP_ACCESS OK: reqId={}, user={}, resource={}, ip={}", reqId, user.getUsername(), resource.getName(), ip);
        accessLogService.log(userId, ip, user.getFullName(), resource.getId(), resource.getName(), resource.getHost(),
                connector.getId(), connector.getName(), Decision.ALLOW, "Xác thực thành công");

        // Trường streamId của HTTP_RESPONSE dùng để gửi vé về Agent
        write(ctx.channel(), HttpResFrame.ok(reqId, ticket.ticket()).encode());
    }

    private void handleResourceAccess(ChannelHandlerContext ctx, byte[] data) {
        ResourceAccessFrame req = new ResourceAccessFrame();
        req.decode(data);

        String reqId = req.getRequestId();
        String resourceId = req.getAppId();
        String ip = clientIp(ctx.channel());
        if (isBlank(reqId) || isBlank(resourceId)) {
            sendResourceFail(ctx, reqId, "Yêu cầu không hợp lệ");
            return;
        }

        // Vé phải do chính kênh này nhận và đúng ứng dụng đang xin truy cập
        AccessTicketRegistry.AccessTicket ticket = accessTicketRegistry.get(req.getTicket());
        if (ticket == null || ticket.agentChannel() != ctx.channel() || !ticket.resourceId().equals(resourceId)) {
            log.warn("[Agent] Vé truy cập không hợp lệ: reqId={}, appId={}, ip={}", reqId, resourceId, ip);
            sendResourceFail(ctx, reqId, "Vé truy cập không hợp lệ hoặc đã hết hạn, hãy mở lại ứng dụng từ Portal");
            return;
        }
        UUID userId = UUID.fromString(ticket.userId());

        RouteTarget target = routingRegistry.getByResourceId(resourceId);
        Resource resource = target == null ? null : resourceRepository.findById(UUID.fromString(target.resourceId())).orElse(null);
        Connector connector = target == null ? null : connectorRepository.findById(UUID.fromString(target.connectorId())).orElse(null);
        if (resource == null || connector == null) {
            sendResourceFail(ctx, reqId, "Ứng dụng không tồn tại hoặc đang tắt");
            return;
        }

        User user = userRepository.findById(userId).orElse(null);
        if (user == null || !Boolean.TRUE.equals(user.getEnabled())) {
            sendResourceFail(ctx, reqId, "User không tồn tại hoặc đã bị khóa");
            return;
        }

        // Kiểm quyền lại cho từng kết nối: rule có thể đã bị thu hồi hoặc đã ra ngoài khung giờ từ lúc cấp vé
        RuleService.AccessDecision decision = ruleService.checkAccess(userId, resource.getId(), ip);
        if (!decision.allowed()) {
            logDeny(userId, ip, user, resourceId, resource, connector, decision.reason());
            sendResourceFail(ctx, reqId, decision.reason());
            return;
        }

        ConnectorConnection connectorConnection = connectorConnectionRegistry.getByConnectorId(target.connectorId());
        if (connectorConnection == null || !connectorConnection.isActive()) {
            logDeny(userId, ip, user, resourceId, resource, connector, "Connector offline");
            sendResourceFail(ctx, reqId, "Connector offline");
            return;
        }

        String streamId = UUID.randomUUID().toString();
        pendingConnectRegistry.add(PendingConnect.builder()
                .userId(userId.toString())
                .resourceId(resourceId)
                .requestId(reqId)
                .streamId(streamId)
                .connectorId(connectorConnection.getConnectorId())
                .clientIp(ip)
                .agentChannel(ctx.channel())
                .build());

        connectorConnection.getChannel()
                .writeAndFlush(new BinaryWebSocketFrame(Unpooled.wrappedBuffer(new ConnectFrame(streamId, resourceId).encode())))
                .addListener(future -> {
                    if (!future.isSuccess()) {
                        pendingConnectRegistry.remove(streamId);
                        log.error("[Agent] Không gửi được CONNECT: streamId={}, lỗi={}", streamId, future.cause().getMessage());
                        sendResourceFail(ctx, reqId, "Không thể gửi yêu cầu đến Connector");
                    }
                });
        log.info("[Agent] RESOURCE_ACCESS OK: user={}, app={}, streamId={}, ip={}", user.getUsername(), resource.getName(), streamId, ip);
    }

    private void handleData(ChannelHandlerContext ctx, byte[] data) {
        DataFrame frame = new DataFrame();
        frame.decode(data);
        relayEngine.forwardToConnector(frame, ctx.channel());
    }

    private void handleClose(ChannelHandlerContext ctx, byte[] data) {
        CloseFrame frame = new CloseFrame();
        frame.decode(data);
        sessionLifecycleService.closeSessionFrom(ctx.channel(), frame.getStreamId(), "CLIENT_CLOSED: " + frame.getReasonText());
    }

    private void logDeny(UUID userId, String ip, User user, String resourceId,
                         Resource resource, Connector connector, String reason) {
        log.warn("[Agent] Từ chối: user={}, app={}, ip={}, lý do={}",
                user != null ? user.getUsername() : userId, resource != null ? resource.getName() : resourceId, ip, reason);
        accessLogService.log(
                userId, ip,
                user != null ? user.getFullName() : "Unknown",
                resource != null ? resource.getId() : null,
                resource != null ? resource.getName() : resourceId,
                resource != null ? resource.getHost() : null,
                connector != null ? connector.getId() : null,
                connector != null ? connector.getName() : null,
                Decision.DENY, reason);
    }

    private void sendHttpFail(ChannelHandlerContext ctx, String reqId, byte status, String reason) {
        write(ctx.channel(), HttpResFrame.failed(reqId, status, reason).encode());
    }

    private void sendResourceFail(ChannelHandlerContext ctx, String reqId, String reason) {
        write(ctx.channel(), ResourceResFrame.failed(reqId, ResourceResFrame.STATUS_ERROR, reason).encode());
    }

    private static void write(Channel channel, byte[] bytes) {
        channel.writeAndFlush(new BinaryWebSocketFrame(Unpooled.wrappedBuffer(bytes)));
    }

    @Override
    public void channelInactive(ChannelHandlerContext ctx) {
        log.info("[Agent] Agent ngắt kết nối: {}", clientIp(ctx.channel()));
        accessTicketRegistry.removeByChannel(ctx.channel());
        sessionLifecycleService.onAgentChannelClosed(ctx.channel());
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
        log.warn("[Agent] Lỗi kết nối {}: {}", clientIp(ctx.channel()), cause.getMessage());
        ctx.close();
    }

    public static String clientIp(Channel channel) {
        if (channel.remoteAddress() instanceof InetSocketAddress isa && isa.getAddress() != null) {
            return isa.getAddress().getHostAddress();
        }
        return "unknown";
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private static UUID parseUuid(String s) {
        try {
            return UUID.fromString(s);
        } catch (Exception e) {
            return null;
        }
    }
}
