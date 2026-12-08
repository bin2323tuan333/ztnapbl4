package com.example.ws;

import com.example.configuration.ConnectorConfig;
import com.example.model.App;
import com.example.protocol.FrameType;
import com.example.protocol.frames.*;
import com.example.routes.RoutingTable;
import com.example.tcp.TcpClient;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.handler.codec.http.websocketx.*;
import io.netty.handler.timeout.IdleState;
import io.netty.handler.timeout.IdleStateEvent;
import lombok.extern.slf4j.Slf4j;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/** Xử lý frame từ server: cập nhật bảng định tuyến, mở/đóng TCP tới tài nguyên, chuyển dữ liệu. */
@Slf4j
public class ConnectorHandler extends SimpleChannelInboundHandler<WebSocketFrame> {

    private static final int ROUTING_PULL_SEC = 10;

    private final ConnectorConfig config;
    private final TcpClient tcpClient;
    private ScheduledFuture<?> pullRoutingTask;

    public ConnectorHandler(ConnectorConfig config, TcpClient tcpClient) {
        this.config = config;
        this.tcpClient = tcpClient;
    }

    @Override
    public void userEventTriggered(ChannelHandlerContext ctx, Object evt) throws Exception {
        if (evt == WebSocketClientProtocolHandler.ClientHandshakeStateEvent.HANDSHAKE_COMPLETE) {
            log.info("Bắt tay WebSocket xong, bắt đầu lấy bảng định tuyến");
            pullRoutingTask = ctx.executor().scheduleAtFixedRate(() -> {
                if (ctx.channel().isActive()) {
                    send(ctx, new RoutingReqFrame(config.getToken()).encode());
                }
            }, 0, ROUTING_PULL_SEC, TimeUnit.SECONDS);
        } else if (evt instanceof IdleStateEvent idle) {
            if (idle.state() == IdleState.WRITER_IDLE) {
                ctx.writeAndFlush(new PingWebSocketFrame());
            } else if (idle.state() == IdleState.READER_IDLE) {
                log.warn("Server không phản hồi, đóng kết nối để kết nối lại");
                ctx.close();
            }
        }
        super.userEventTriggered(ctx, evt);
    }

    @Override
    public void channelInactive(ChannelHandlerContext ctx) throws Exception {
        if (pullRoutingTask != null) pullRoutingTask.cancel(false);
        tcpClient.closeAll();
        super.channelInactive(ctx);
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
        log.error("Lỗi kết nối WebSocket: {}", cause.getMessage());
        ctx.close();
    }

    @Override
    protected void channelRead0(ChannelHandlerContext ctx, WebSocketFrame frame) {
        if (!(frame instanceof BinaryWebSocketFrame bin)) return;

        ByteBuf buf = bin.content();
        if (buf.readableBytes() < 1) return;

        byte type = buf.getByte(buf.readerIndex());
        byte[] data = ByteBufUtil.getBytes(buf);
        try {
            switch (type) {
                case FrameType.CONNECT -> handleConnect(ctx, data);
                case FrameType.DATA -> handleData(data);
                case FrameType.CLOSE -> handleClose(data);
                case FrameType.ROUTING_RESPONSE -> handleRoutingRes(data);
                default -> log.warn("Frame không hỗ trợ: {}", FrameType.getName(type));
            }
        } catch (Exception e) {
            log.error("Lỗi xử lý frame {}", FrameType.getName(type), e);
        }
    }

    private void handleRoutingRes(byte[] data) {
        RoutingResFrame resFrame = new RoutingResFrame();
        resFrame.decode(data);
        ConnectorClient.getInstance().markRegistered();
        List<App> apps = resFrame.getApps();
        if (apps == null) return;

        Map<String, App> newRoutes = new HashMap<>();
        for (App app : apps) {
            newRoutes.put(app.getId(), app);
        }
        RoutingTable.getInstance().replaceAll(newRoutes);
    }

    private void handleConnect(ChannelHandlerContext ctx, byte[] data) {
        ConnectFrame connectFrame = new ConnectFrame();
        connectFrame.decode(data);

        String streamId = connectFrame.getStreamId();
        App app = RoutingTable.getInstance().get(connectFrame.getAppId());
        if (app == null) {
            log.warn("Không có ứng dụng {} trong bảng định tuyến", connectFrame.getAppId());
            send(ctx, new ConnectAckFrame(streamId, ConnectAckFrame.STATUS_APP_NOT_FOUND,
                    "App not found on connector").encode());
            return;
        }

        log.info("CONNECT stream={} tới {} ({}:{})", streamId, app.getName(), app.getHost(), app.getPort());
        tcpClient.connect(streamId, app.getHost(), app.getPort()).addListener(future -> {
            if (future.isSuccess()) {
                send(ctx, new ConnectAckFrame(streamId, ConnectAckFrame.STATUS_OK, "").encode());
            } else {
                send(ctx, new ConnectAckFrame(streamId, ConnectAckFrame.STATUS_CONNECT_FAILED,
                        "TCP connect failed").encode());
            }
        });
    }

    private void handleData(byte[] data) {
        DataFrame frame = new DataFrame();
        frame.decode(data);
        tcpClient.sendData(frame.getStreamId(), frame.getData());
    }

    private void handleClose(byte[] data) {
        CloseFrame frame = new CloseFrame();
        frame.decode(data);
        log.info("Server đóng stream={} ({})", frame.getStreamId(), frame.getReasonText());
        tcpClient.close(frame.getStreamId());
    }

    private static void send(ChannelHandlerContext ctx, byte[] encoded) {
        ctx.writeAndFlush(new BinaryWebSocketFrame(Unpooled.wrappedBuffer(encoded)));
    }
}
