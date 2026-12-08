package org.example.tunnel;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.handler.codec.http.HttpResponseStatus;
import io.netty.handler.codec.http.websocketx.*;
import io.netty.handler.timeout.IdleState;
import io.netty.handler.timeout.IdleStateEvent;
import org.example.Factory;
import org.example.cache.PendingHttpRequest;
import org.example.http.HttpResponses;
import org.example.launcher.AppLauncher;
import org.example.listener.LocalHandler;
import org.example.listener.LocalServer;
import org.example.protocol.FrameType;
import org.example.protocol.frames.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;

/** Xử lý frame server gửi về Agent: kết quả HTTP_ACCESS / RESOURCE_ACCESS, DATA, CLOSE. */
public class TunnelHandler extends SimpleChannelInboundHandler<WebSocketFrame> {
    private static final Logger log = LoggerFactory.getLogger(TunnelHandler.class);

    @Override
    protected void channelRead0(ChannelHandlerContext ctx, WebSocketFrame frame) {
        if (!(frame instanceof BinaryWebSocketFrame bin)) return;
        ByteBuf buf = bin.content();
        if (!buf.isReadable()) return;

        byte type = buf.getByte(buf.readerIndex());
        byte[] data = ByteBufUtil.getBytes(buf);
        try {
            switch (type) {
                case FrameType.RESOURCE_RESPONSE -> handleResourceRes(data);
                case FrameType.HTTP_RESPONSE -> handleHttpRes(data);
                case FrameType.DATA -> handleData(data);
                case FrameType.CLOSE -> handleClose(data);
                default -> log.warn("Frame không hỗ trợ: {}", FrameType.getName(type));
            }
        } catch (Exception e) {
            log.error("Lỗi xử lý frame {}", FrameType.getName(type), e);
        }
    }

    @Override
    public void userEventTriggered(ChannelHandlerContext ctx, Object evt) throws Exception {
        if (evt == WebSocketClientProtocolHandler.ClientHandshakeStateEvent.HANDSHAKE_COMPLETE) {
            Factory.tunnelClient.onHandshakeComplete(ctx.channel());
            return;
        }
        if (evt instanceof IdleStateEvent idle) {
            if (idle.state() == IdleState.WRITER_IDLE) {
                ctx.writeAndFlush(new PingWebSocketFrame());
            } else if (idle.state() == IdleState.READER_IDLE) {
                log.warn("Server không phản hồi, đóng tunnel");
                ctx.close();
            }
            return;
        }
        super.userEventTriggered(ctx, evt);
    }

    private void handleResourceRes(byte[] data) {
        ResourceResFrame resFrame = new ResourceResFrame();
        resFrame.decode(data);
        String reqId = resFrame.getRequestId();
        Channel localChannel = Factory.clientOpenRegistry.remove(reqId);
        if (localChannel == null || !localChannel.isActive()) return;

        LocalHandler localHandler = localChannel.pipeline().get(LocalHandler.class);
        if (localHandler == null) {
            localChannel.close();
            return;
        }
        if (resFrame.isOk()) {
            String streamId = resFrame.getStreamId();
            localChannel.eventLoop().execute(() -> localHandler.onAccessSuccess(streamId));
        } else {
            String reason = resFrame.getReason();
            localChannel.eventLoop().execute(() -> localHandler.onAccessDenied(reason));
        }
    }

    private void handleHttpRes(byte[] data) {
        HttpResFrame resFrame = new HttpResFrame();
        resFrame.decode(data);
        PendingHttpRequest.Entry entry = Factory.pendingHttpRequest.remove(resFrame.getRequestId());
        if (entry == null || !entry.channel().isActive()) return;

        if (!resFrame.isOk()) {
            HttpResponseStatus status = switch (resFrame.getStatus()) {
                case HttpResFrame.STATUS_AUTH_FAILED -> HttpResponseStatus.UNAUTHORIZED;
                case HttpResFrame.STATUS_FORBIDDEN -> HttpResponseStatus.FORBIDDEN;
                default -> HttpResponseStatus.INTERNAL_SERVER_ERROR;
            };
            HttpResponses.error(entry.channel(), status, resFrame.getReason());
            return;
        }

        LocalServer server = new LocalServer(entry.resourceId(), resFrame.getStreamId());
        int port = server.start();
        if (port == 0) {
            HttpResponses.error(entry.channel(), HttpResponseStatus.INTERNAL_SERVER_ERROR, "Không mở được cổng local");
            return;
        }

        AppLauncher launcher = AppLauncher.forType(entry.type());
        if (launcher != null) {
            try {
                launcher.launch(port);
            } catch (Exception e) {
                log.warn("Không tự mở được ứng dụng ({}), hãy kết nối thủ công tới 127.0.0.1:{}", e.getMessage(), port);
            }
        }
        HttpResponses.success(entry.channel(), port);
    }

    private void handleData(byte[] data) {
        DataFrame dataFrame = new DataFrame();
        dataFrame.decode(data);
        Channel channel = Factory.streamRegistry.get(dataFrame.getStreamId());
        if (channel != null && channel.isActive()) {
            channel.writeAndFlush(Unpooled.wrappedBuffer(dataFrame.getData()));
        } else {
            Factory.tunnelClient.sendStreamClose(dataFrame.getStreamId());
        }
    }

    private void handleClose(byte[] data) {
        CloseFrame closeFrame = new CloseFrame();
        closeFrame.decode(data);
        Channel channel = Factory.streamRegistry.remove(closeFrame.getStreamId());
        if (channel != null) channel.close();
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
        Throwable root = cause;
        while (root.getCause() != null) root = root.getCause();
        if (!(cause instanceof IOException) || root != cause) {
            log.error("Lỗi tunnel: {}", root.getMessage());
        }
        ctx.close();
    }

    @Override
    public void channelInactive(ChannelHandlerContext ctx) throws Exception {
        Factory.tunnelClient.onDisconnected(ctx.channel());
        super.channelInactive(ctx);
    }
}
