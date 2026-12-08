package com.example.ws;

import com.example.configuration.ConnectorConfig;
import com.example.protocol.frames.CloseFrame;
import com.example.tcp.TcpClient;
import io.netty.bootstrap.Bootstrap;
import io.netty.buffer.Unpooled;
import io.netty.channel.*;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioSocketChannel;
import io.netty.handler.codec.http.DefaultHttpHeaders;
import io.netty.handler.codec.http.HttpClientCodec;
import io.netty.handler.codec.http.HttpObjectAggregator;
import io.netty.handler.codec.http.websocketx.BinaryWebSocketFrame;
import io.netty.handler.codec.http.websocketx.WebSocketClientProtocolHandler;
import io.netty.handler.codec.http.websocketx.WebSocketVersion;
import io.netty.handler.ssl.SslContext;
import io.netty.handler.timeout.IdleStateHandler;
import lombok.extern.slf4j.Slf4j;

import java.net.URI;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/** Giữ kết nối WebSocket tới server, tự kết nối lại khi mất. */
@Slf4j
public class ConnectorClient {
    private static final ConnectorClient INSTANCE = new ConnectorClient();

    public static ConnectorClient getInstance() {
        return INSTANCE;
    }

    private ConnectorClient() {}

    private static final int CONNECT_TIMEOUT_MS = 10_000;
    private static final int MAX_FRAME_SIZE = 1024 * 1024;
    private static final int MAX_RECONNECT_DELAY_SEC = 10;

    private final ConnectorConfig config = ConnectorConfig.getInstance();
    private final EventLoopGroup group = new NioEventLoopGroup();
    private final AtomicBoolean stopped = new AtomicBoolean(false);
    private volatile Channel currentChannel;
    /** Server đã gửi bảng định tuyến trong kết nối hiện tại, tức là đã chấp nhận token. */
    private volatile boolean registered;

    public Channel getCurrentChannel() {
        return currentChannel;
    }

    public void start() {
        int delay = 1;
        while (!stopped.get()) {
            try {
                registered = false;
                connectOnce();
                if (registered) {
                    delay = 1;
                } else {
                    log.warn("Server đóng kết nối khi chưa nhận connector: CONNECTOR_TOKEN sai hoặc connector đang tắt trên trang Connectors.");
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            } catch (Exception e) {
                log.error("Kết nối tới server thất bại: {}", rootMessage(e));
            }

            if (stopped.get()) break;
            try {
                TimeUnit.SECONDS.sleep(delay);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
            delay = Math.min(delay * 2, MAX_RECONNECT_DELAY_SEC);
        }
        log.info("Connector đã dừng");
    }

    private void connectOnce() throws Exception {
        URI uri = URI.create(config.getServerUrl());
        String host = uri.getHost();
        int port = resolvePort(uri);
        SslContext sslContext = "wss".equals(uri.getScheme()) ? ClientSsl.build(config) : null;

        Bootstrap b = new Bootstrap();
        b.group(group)
                .channel(NioSocketChannel.class)
                .option(ChannelOption.TCP_NODELAY, true)
                .option(ChannelOption.SO_KEEPALIVE, true)
                .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, CONNECT_TIMEOUT_MS)
                .handler(new ChannelInitializer<SocketChannel>() {
                    @Override
                    protected void initChannel(SocketChannel ch) {
                        ChannelPipeline p = ch.pipeline();
                        if (sslContext != null) {
                            p.addLast(sslContext.newHandler(ch.alloc(), host, port));
                        }
                        p.addLast(new IdleStateHandler(60, 30, 0, TimeUnit.SECONDS));
                        p.addLast(new HttpClientCodec());
                        p.addLast(new HttpObjectAggregator(MAX_FRAME_SIZE));

                        DefaultHttpHeaders headers = new DefaultHttpHeaders();
                        headers.add("Authorization", "Bearer " + config.getToken());
                        p.addLast(new WebSocketClientProtocolHandler(
                                uri, WebSocketVersion.V13, null, false, headers, MAX_FRAME_SIZE));
                        p.addLast(new ConnectorHandler(config, TcpClient.getInstance()));
                    }
                });

        Channel channel = b.connect(host, port).sync().channel();
        currentChannel = channel;
        log.info("Đã kết nối tới {}", config.getServerUrl());
        try {
            channel.closeFuture().sync();
        } finally {
            currentChannel = null;
            log.info("Mất kết nối tới {}", config.getServerUrl());
        }
    }

    void markRegistered() {
        if (!registered) {
            registered = true;
            log.info("Server đã chấp nhận connector");
        }
    }

    public void stop() {
        if (!stopped.compareAndSet(false, true)) return;
        log.info("Đang dừng connector...");
        TcpClient.getInstance().closeAll();
        Channel ch = currentChannel;
        if (ch != null && ch.isActive()) {
            ch.close().awaitUninterruptibly(2, TimeUnit.SECONDS);
        }
        group.shutdownGracefully(0, 2, TimeUnit.SECONDS);
        TcpClient.getInstance().shutdown();
    }

    /** Gửi frame nhị phân lên server; bỏ qua nếu đang mất kết nối. */
    public boolean send(byte[] encoded) {
        Channel ch = currentChannel;
        if (ch == null || !ch.isActive()) return false;
        ch.writeAndFlush(new BinaryWebSocketFrame(Unpooled.wrappedBuffer(encoded)));
        return true;
    }

    public void sendClose(String streamId, byte reason) {
        send(new CloseFrame(streamId, reason).encode());
    }

    private static int resolvePort(URI uri) {
        if (uri.getPort() != -1) return uri.getPort();
        return "wss".equals(uri.getScheme()) ? 443 : 80;
    }

    private static String rootMessage(Throwable e) {
        Throwable t = e;
        while (t.getCause() != null) t = t.getCause();
        return t.getClass().getSimpleName() + ": " + t.getMessage();
    }
}
