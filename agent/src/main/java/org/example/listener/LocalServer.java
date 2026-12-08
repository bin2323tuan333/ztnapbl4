package org.example.listener;

import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.Channel;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.util.concurrent.ScheduledFuture;
import org.example.Factory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.InetSocketAddress;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Cổng local (127.0.0.1, cổng ngẫu nhiên) cho một lần bấm "Truy cập".
 * Mỗi kết nối vào cổng này thành một stream qua tunnel, dùng chung vé server đã cấp.
 * Cổng tự đóng khi không còn kết nối nào trong {@code AGENT_LOCAL_IDLE_MINUTES} phút,
 * hoặc khi tunnel tới server bị mất (vé gắn với kết nối tunnel cũ nên không còn dùng được).
 */
public class LocalServer {
    private static final Logger log = LoggerFactory.getLogger(LocalServer.class);

    private final String resourceId;
    private final String ticket;
    private final AtomicInteger activeConnections = new AtomicInteger();
    private volatile long lastActivity = System.currentTimeMillis();

    private Channel channel;
    private ScheduledFuture<?> idleCheck;

    public LocalServer(String resourceId, String ticket) {
        this.resourceId = resourceId;
        this.ticket = ticket;
    }

    /** Mở cổng, trả về số cổng (0 nếu thất bại). */
    public int start() {
        ServerBootstrap b = new ServerBootstrap();
        b.group(Factory.bossGroup, Factory.workerGroup)
                .channel(NioServerSocketChannel.class)
                .childHandler(new LocalServerInitializer(this));
        try {
            channel = b.bind("127.0.0.1", 0).sync().channel();
        } catch (Exception e) {
            log.error("Không mở được cổng local: {}", e.getMessage());
            return 0;
        }

        long idleMs = TimeUnit.MINUTES.toMillis(Math.max(1, Factory.agentConfig.getLocalIdleMinutes()));
        idleCheck = channel.eventLoop().scheduleAtFixedRate(() -> {
            if (activeConnections.get() == 0 && System.currentTimeMillis() - lastActivity > idleMs) {
                log.info("Đóng cổng {} vì không dùng quá {} phút", port(), idleMs / 60000);
                close();
            }
        }, 30, 30, TimeUnit.SECONDS);
        channel.closeFuture().addListener(f -> {
            if (idleCheck != null) idleCheck.cancel(false);
            Factory.localServerRegistry.remove(this);
        });

        Factory.localServerRegistry.add(this);
        int port = port();
        log.info("Mở cổng local 127.0.0.1:{} cho ứng dụng {}", port, resourceId);
        return port;
    }

    void onConnectionOpened() {
        activeConnections.incrementAndGet();
        lastActivity = System.currentTimeMillis();
    }

    void onConnectionClosed() {
        activeConnections.decrementAndGet();
        lastActivity = System.currentTimeMillis();
    }

    public void close() {
        if (channel != null) channel.close();
    }

    public int port() {
        return channel == null ? 0 : ((InetSocketAddress) channel.localAddress()).getPort();
    }

    String getResourceId() {
        return resourceId;
    }

    String getTicket() {
        return ticket;
    }
}
