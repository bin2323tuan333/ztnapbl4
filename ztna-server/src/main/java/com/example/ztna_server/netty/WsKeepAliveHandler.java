package com.example.ztna_server.netty;

import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.http.websocketx.PingWebSocketFrame;
import io.netty.handler.codec.http.websocketx.WebSocketServerProtocolHandler;
import io.netty.handler.timeout.IdleState;
import io.netty.handler.timeout.IdleStateEvent;
import lombok.extern.slf4j.Slf4j;

/**
 * Giữ kết nối WebSocket và phát hiện kết nối chết (rút cáp, máy tắt đột ngột):
 * không gửi gì trong 30 giây thì gửi Ping; không nhận gì (kể cả Pong) trong 60 giây thì đóng kết nối,
 * để connector chuyển sang Offline và các phiên của nó được đóng.
 */
@Slf4j
public class WsKeepAliveHandler extends ChannelDuplexHandler {

    private boolean handshakeDone;

    @Override
    public void userEventTriggered(ChannelHandlerContext ctx, Object evt) throws Exception {
        if (evt instanceof WebSocketServerProtocolHandler.HandshakeComplete) {
            handshakeDone = true;
        } else if (evt instanceof IdleStateEvent idle) {
            if (idle.state() == IdleState.READER_IDLE) {
                log.warn("[KeepAlive] Không nhận được gì trong 60 giây, đóng kết nối {}", ctx.channel().remoteAddress());
                ctx.close();
                return;
            }
            if (idle.state() == IdleState.WRITER_IDLE && handshakeDone) {
                ctx.writeAndFlush(new PingWebSocketFrame());
                return;
            }
        }
        super.userEventTriggered(ctx, evt);
    }
}
