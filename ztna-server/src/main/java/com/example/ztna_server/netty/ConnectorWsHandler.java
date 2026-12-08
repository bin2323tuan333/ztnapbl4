package com.example.ztna_server.netty;

import com.example.ztna_server.dto.internal.App;
import com.example.ztna_server.entity.Connector;
import com.example.ztna_server.enums.TargetType;
import com.example.ztna_server.protocol.FrameType;
import com.example.ztna_server.protocol.frames.CloseFrame;
import com.example.ztna_server.protocol.frames.ConnectAckFrame;
import com.example.ztna_server.protocol.frames.DataFrame;
import com.example.ztna_server.protocol.frames.ResourceResFrame;
import com.example.ztna_server.protocol.frames.RoutingReqFrame;
import com.example.ztna_server.protocol.frames.RoutingResFrame;
import com.example.ztna_server.repository.ConnectorRepository;
import com.example.ztna_server.runtime.connection.agent.PendingConnect;
import com.example.ztna_server.runtime.connection.agent.PendingConnectRegistry;
import com.example.ztna_server.runtime.connection.connector.ConnectorConnection;
import com.example.ztna_server.runtime.connection.connector.ConnectorConnectionRegistry;
import com.example.ztna_server.runtime.relay.RelayEngine;
import com.example.ztna_server.runtime.relay.RelayResult;
import com.example.ztna_server.runtime.routing.RoutingRegistry;
import com.example.ztna_server.service.AuditService;
import com.example.ztna_server.service.SessionLifecycleService;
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

import java.util.List;
import java.util.UUID;

/**
 * Xử lý kết nối WebSocket từ Connector (cổng 8443, /connector).
 * <ul>
 *   <li>ROUTING_REQUEST: lần đầu là đăng ký (kiểm connectionString và connector còn bật), các lần sau là xin lại
 *       bảng định tuyến. Server trả ROUTING_RESPONSE gồm các ứng dụng của connector.</li>
 *   <li>CONNECT_ACK: Connector báo đã mở (hoặc không mở được) TCP tới ứng dụng cho một stream.</li>
 *   <li>DATA / CLOSE: dữ liệu và lệnh đóng của stream, chỉ nhận từ đúng kết nối hiện tại của connector.</li>
 * </ul>
 */
@Slf4j
@Component
@Scope("prototype")
@RequiredArgsConstructor
public class ConnectorWsHandler extends SimpleChannelInboundHandler<WebSocketFrame> {

    private final RoutingRegistry routingRegistry;
    private final ConnectorConnectionRegistry connectorConnectionRegistry;
    private final SessionLifecycleService sessionLifecycleService;
    private final ConnectorRepository connectorRepository;
    private final PendingConnectRegistry pendingConnectRegistry;
    private final RelayEngine relayEngine;
    private final AuditService auditService;

    private volatile String connectorId;
    private volatile String connectorName;
    private volatile String connectionId;
    private volatile boolean registered = false;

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
        if (!(frame instanceof BinaryWebSocketFrame bin)) {
            return;
        }

        ByteBuf buf = bin.content();
        if (!buf.isReadable()) {
            return;
        }
        byte type = buf.getByte(buf.readerIndex());
        byte[] data = ByteBufUtil.getBytes(buf);

        try {
            switch (type) {
                case FrameType.ROUTING_REQUEST -> handleRoutingReq(ctx, data);
                case FrameType.CONNECT_ACK -> handleConnectAck(ctx, data);
                case FrameType.DATA -> handleData(ctx, data);
                case FrameType.CLOSE -> handleClose(ctx, data);
                default -> log.warn("[Connector] Frame không hỗ trợ: 0x{}", String.format("%02X", type));
            }
        } catch (Exception e) {
            log.error("[Connector] Lỗi xử lý frame 0x{}", String.format("%02X", type), e);
        }
    }

    private void handleRoutingReq(ChannelHandlerContext ctx, byte[] data) {
        RoutingReqFrame req = new RoutingReqFrame();
        req.decode(data);

        String connectionString = req.getConnectorId();
        if (connectionString == null || connectionString.isBlank()) {
            log.warn("[Connector] Thiếu connectionString, đóng kết nối");
            ctx.close();
            return;
        }

        if (registered) {
            if (!isCurrentConnection(ctx.channel())) {
                ctx.close();
                return;
            }
            // Kiểm lại trạng thái mỗi lần connector xin routing: đã bị tắt hoặc xoá thì ngắt
            boolean stillEnabled = connectorRepository.findById(UUID.fromString(connectorId))
                    .map(Connector::isEnabled)
                    .orElse(false);
            if (!stillEnabled) {
                log.warn("[Connector] Connector đã bị tắt hoặc xoá, ngắt kết nối: {}", connectorName);
                connectorConnectionRegistry.removeByConnectorId(connectorId);
                ctx.close();
                return;
            }
            sendRoutingTable(ctx);
            return;
        }

        Connector connector = connectorRepository.findByConnectionString(connectionString).orElse(null);
        if (connector == null || !connector.isEnabled()) {
            log.warn("[Connector] Token sai hoặc connector đang tắt, từ chối kết nối từ {}", AgentWsHandler.clientIp(ctx.channel()));
            ctx.close();
            return;
        }

        String newConnectorId = connector.getId().toString();
        ConnectorConnection oldConnection = connectorConnectionRegistry.getByConnectorId(newConnectorId);
        if (oldConnection != null && oldConnection.getChannel() != ctx.channel()) {
            // Connector nối lại bằng kết nối mới: các phiên của kết nối cũ phải đóng hết rồi gỡ kết nối cũ
            log.warn("[Connector] Thay kết nối cũ của connector {}", connector.getName());
            sessionLifecycleService.onConnectorDisconnect(newConnectorId);
            connectorConnectionRegistry.remove(oldConnection.getConnectionId());
        }

        ConnectorConnection connection = connectorConnectionRegistry.register(newConnectorId, ctx.channel());
        this.connectorId = newConnectorId;
        this.connectorName = connector.getName();
        this.connectionId = connection.getConnectionId();
        this.registered = true;

        log.info("[Connector] Online: {} ({}) từ {}", connectorName, connectorId, connection.getRemoteIp());
        audit("CONNECTOR_ONLINE", connection.getRemoteIp());
        sendRoutingTable(ctx);
    }

    private void sendRoutingTable(ChannelHandlerContext ctx) {
        if (!isCurrentConnection(ctx.channel())) {
            return;
        }
        List<App> apps = routingRegistry.getByConnectorId(connectorId).stream()
                .map(t -> new App(t.resourceId(), t.resourceName(), t.host(), t.port()))
                .toList();

        RoutingResFrame response = new RoutingResFrame();
        response.setAppCount(apps.size());
        response.setApps(apps);
        ctx.writeAndFlush(new BinaryWebSocketFrame(Unpooled.wrappedBuffer(response.encode())));
        log.info("[Connector] Đã gửi bảng định tuyến cho {}: {} ứng dụng", connectorName, apps.size());
    }

    private void handleConnectAck(ChannelHandlerContext ctx, byte[] data) {
        if (!isCurrentConnection(ctx.channel())) {
            log.warn("[Connector] Bỏ qua CONNECT_ACK từ kết nối cũ");
            return;
        }
        ConnectAckFrame ack = new ConnectAckFrame();
        ack.decode(data);
        String streamId = ack.getStreamId();

        PendingConnect pending = pendingConnectRegistry.get(streamId);
        if (pending == null) {
            sendCloseToConnector(ctx.channel(), streamId);
            return;
        }
        if (!ack.isOk()) {
            pendingConnectRegistry.remove(streamId);
            log.warn("[Connector] {} không mở được TCP tới ứng dụng, stream={}", connectorName, streamId);
            sendResourceFail(pending.getAgentChannel(), pending.getRequestId(), "Không kết nối được tới ứng dụng nội bộ");
            return;
        }
        sessionLifecycleService.openSession(streamId);
    }

    private void handleData(ChannelHandlerContext ctx, byte[] data) {
        DataFrame frame = new DataFrame();
        frame.decode(data);
        RelayResult result = relayEngine.forwardToAgent(frame, ctx.channel());
        if (result == RelayResult.SESSION_NOT_FOUND) {
            // Phiên đã bị đóng phía server: báo connector đóng TCP tương ứng để không treo
            sendCloseToConnector(ctx.channel(), frame.getStreamId());
        }
    }

    private void handleClose(ChannelHandlerContext ctx, byte[] data) {
        if (!isCurrentConnection(ctx.channel())) {
            return;
        }
        CloseFrame frame = new CloseFrame();
        frame.decode(data);
        sessionLifecycleService.closeSessionFrom(ctx.channel(), frame.getStreamId(), "APP_CLOSED: " + frame.getReasonText());
    }

    private boolean isCurrentConnection(Channel channel) {
        if (!registered || connectorId == null) {
            return false;
        }
        ConnectorConnection current = connectorConnectionRegistry.getByConnectorId(connectorId);
        return current != null && current.getChannel() == channel && current.getConnectionId().equals(connectionId);
    }

    @Override
    public void channelInactive(ChannelHandlerContext ctx) {
        if (!registered || connectorId == null || connectionId == null) {
            return;
        }
        ConnectorConnection current = connectorConnectionRegistry.getByConnectorId(connectorId);
        // current == null: admin đã tắt/xoá connector (registry đã gỡ trước khi kênh đóng).
        // current là kênh này: mất kết nối bình thường. Hai trường hợp này đều phải đóng phiên.
        // current là kênh khác: connector đã nối lại bằng kết nối mới, không đụng phiên của kết nối mới.
        if (current == null || current.getChannel() == ctx.channel()) {
            if (current != null) {
                connectorConnectionRegistry.remove(current.getConnectionId());
            }
            log.info("[Connector] Offline: {} ({})", connectorName, connectorId);
            audit("CONNECTOR_OFFLINE", AgentWsHandler.clientIp(ctx.channel()));
            sessionLifecycleService.onConnectorDisconnect(connectorId);
        }
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
        log.warn("[Connector] Lỗi kết nối {}: {}", connectorName != null ? connectorName : AgentWsHandler.clientIp(ctx.channel()),
                cause.getMessage());
        ctx.close();
    }

    private void audit(String action, String ip) {
        try {
            auditService.log(null, "SYSTEM", action, TargetType.CONNECTOR, connectorId, connectorName, ip);
        } catch (Exception e) {
            log.warn("[Connector] Không ghi được audit {}: {}", action, e.getMessage());
        }
    }

    private void sendCloseToConnector(Channel connectorChannel, String streamId) {
        if (connectorChannel == null || !connectorChannel.isActive()) return;
        CloseFrame close = new CloseFrame(streamId, CloseFrame.REASON_APP_CLOSED);
        connectorChannel.writeAndFlush(new BinaryWebSocketFrame(Unpooled.wrappedBuffer(close.encode())));
    }

    private void sendResourceFail(Channel agentChannel, String requestId, String reason) {
        if (agentChannel == null || !agentChannel.isActive()) return;
        ResourceResFrame frame = ResourceResFrame.failed(requestId, ResourceResFrame.STATUS_ERROR, reason);
        agentChannel.writeAndFlush(new BinaryWebSocketFrame(Unpooled.wrappedBuffer(frame.encode())));
    }
}
