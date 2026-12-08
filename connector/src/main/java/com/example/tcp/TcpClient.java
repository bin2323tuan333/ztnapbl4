package com.example.tcp;

import com.example.protocol.frames.CloseFrame;
import com.example.routes.TcpManager;
import com.example.ws.ConnectorClient;
import io.netty.bootstrap.Bootstrap;
import io.netty.buffer.Unpooled;
import io.netty.channel.*;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioSocketChannel;
import lombok.extern.slf4j.Slf4j;

import java.util.concurrent.TimeUnit;

/** Mở và quản lý các kết nối TCP từ connector tới tài nguyên nội bộ. */
@Slf4j
public class TcpClient {
    private static final TcpClient INSTANCE = new TcpClient();

    public static TcpClient getInstance() {
        return INSTANCE;
    }

    private TcpClient() {}

    private static final int CONNECT_TIMEOUT_MS = 5000;
    private final EventLoopGroup group = new NioEventLoopGroup();

    public ChannelFuture connect(String streamId, String host, int port) {
        Bootstrap b = new Bootstrap();
        b.group(group)
                .channel(NioSocketChannel.class)
                .option(ChannelOption.TCP_NODELAY, true)
                .option(ChannelOption.SO_KEEPALIVE, true)
                .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, CONNECT_TIMEOUT_MS)
                .option(ChannelOption.RCVBUF_ALLOCATOR, new FixedRecvByteBufAllocator(16 * 1024))
                .handler(new ChannelInitializer<SocketChannel>() {
                    @Override
                    protected void initChannel(SocketChannel ch) {
                        ch.pipeline().addLast(new TcpToWsHandler(streamId));
                    }
                });

        ChannelFuture future = b.connect(host, port);
        future.addListener((ChannelFutureListener) f -> {
            if (f.isSuccess()) {
                TcpManager.getInstance().add(streamId, f.channel());
                log.info("TCP đã mở: stream={}, {}:{}", streamId, host, port);
            } else {
                log.warn("TCP thất bại: stream={}, {}:{}, lỗi={}", streamId, host, port, f.cause().getMessage());
            }
        });
        return future;
    }

    /** Server yêu cầu đóng: gỡ khỏi bảng trước để channelInactive không gửi CLOSE ngược lại. */
    public void close(String streamId) {
        Channel channel = TcpManager.getInstance().remove(streamId);
        if (channel != null) channel.close();
    }

    public void closeAll() {
        for (String streamId : TcpManager.getInstance().streamIds()) {
            close(streamId);
        }
    }

    public void sendData(String streamId, byte[] payload) {
        if (payload == null || payload.length == 0) return;

        Channel tcpChannel = TcpManager.getInstance().getChannel(streamId);
        if (tcpChannel == null || !tcpChannel.isActive()) {
            TcpManager.getInstance().remove(streamId);
            ConnectorClient.getInstance().sendClose(streamId, CloseFrame.REASON_APP_CLOSED);
            return;
        }
        tcpChannel.writeAndFlush(Unpooled.wrappedBuffer(payload));
    }

    public void shutdown() {
        group.shutdownGracefully(0, 2, TimeUnit.SECONDS);
    }
}
