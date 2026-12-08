package com.example.tcp;

import com.example.protocol.frames.CloseFrame;
import com.example.protocol.frames.DataFrame;
import com.example.routes.TcpManager;
import com.example.ws.ConnectorClient;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import lombok.extern.slf4j.Slf4j;

/** Chuyển dữ liệu từ tài nguyên lên server; báo CLOSE khi tài nguyên tự đóng kết nối. */
@Slf4j
public class TcpToWsHandler extends SimpleChannelInboundHandler<ByteBuf> {
    private final String streamId;

    public TcpToWsHandler(String streamId) {
        this.streamId = streamId;
    }

    @Override
    protected void channelRead0(ChannelHandlerContext ctx, ByteBuf msg) {
        if (!msg.isReadable()) return;
        byte[] payload = ByteBufUtil.getBytes(msg);
        if (!ConnectorClient.getInstance().send(new DataFrame(streamId, payload).encode())) {
            ctx.close();
        }
    }

    @Override
    public void channelInactive(ChannelHandlerContext ctx) {
        if (TcpManager.getInstance().remove(streamId) != null) {
            log.info("Tài nguyên đóng kết nối stream={}", streamId);
            ConnectorClient.getInstance().sendClose(streamId, CloseFrame.REASON_APP_CLOSED);
        }
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
        log.warn("Lỗi TCP stream={}: {}", streamId, cause.getMessage());
        if (TcpManager.getInstance().remove(streamId) != null) {
            ConnectorClient.getInstance().sendClose(streamId, CloseFrame.REASON_APP_ERROR);
        }
        ctx.close();
    }
}
