package org.example.tunnel;

import io.netty.bootstrap.Bootstrap;
import io.netty.buffer.Unpooled;
import io.netty.channel.Channel;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelOption;
import io.netty.channel.socket.nio.NioSocketChannel;
import io.netty.handler.codec.http.HttpResponseStatus;
import io.netty.handler.codec.http.websocketx.BinaryWebSocketFrame;
import io.netty.handler.ssl.SslContext;
import org.example.AgentConfig;
import org.example.Factory;
import org.example.cache.PendingHttpRequest;
import org.example.http.HttpResponses;
import org.example.protocol.frames.CloseFrame;
import org.example.protocol.frames.DataFrame;
import org.example.protocol.frames.HttpAccessFrame;
import org.example.protocol.frames.ResourceAccessFrame;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Kết nối WebSocket từ Agent tới server. Chỉ kết nối khi có yêu cầu (lần đầu bấm "Truy cập"),
 * các frame gửi lúc đang kết nối được xếp hàng và gửi ngay sau khi bắt tay xong.
 */
public class TunnelClient {
    private static final Logger log = LoggerFactory.getLogger(TunnelClient.class);
    private static final int CONNECT_TIMEOUT_MS = 10_000;

    private final AgentConfig agentConfig = Factory.agentConfig;
    private final Queue<byte[]> pendingFrames = new ConcurrentLinkedQueue<>();

    private volatile Channel currentChannel;
    private Channel connectingChannel;
    private boolean connecting;
    private boolean stopped;

    public void sendHttpAccess(String reqId, String resourceId, String jwt) {
        sendAndConnect(new HttpAccessFrame(reqId, resourceId, jwt).encode());
    }

    public void sendResourceAccess(String reqId, String resourceId, String ticket) {
        sendAndConnect(new ResourceAccessFrame(reqId, resourceId, ticket).encode());
    }

    public boolean sendStreamData(String streamId, byte[] data) {
        return sendIfReady(new DataFrame(streamId, data).encode());
    }

    public boolean sendStreamClose(String streamId) {
        return sendIfReady(new CloseFrame(streamId).encode());
    }

    private synchronized void sendAndConnect(byte[] data) {
        if (stopped) return;
        if (isReady()) {
            writeFrame(currentChannel, data);
            return;
        }
        pendingFrames.offer(data);
        if (!connecting) connect();
    }

    private synchronized boolean sendIfReady(byte[] data) {
        if (stopped || !isReady()) return false;
        writeFrame(currentChannel, data);
        return true;
    }

    private void connect() {
        connecting = true;
        try {
            URI uri = URI.create(agentConfig.getGatewayUrl());
            int port = uri.getPort() != -1 ? uri.getPort() : (agentConfig.isSecure() ? 443 : 80);
            SslContext sslContext = agentConfig.isSecure() ? ClientSsl.build(agentConfig) : null;

            log.info("Đang kết nối tới {}", agentConfig.getGatewayUrl());
            ChannelFuture future = new Bootstrap()
                    .group(Factory.tunnelGroup)
                    .channel(NioSocketChannel.class)
                    .option(ChannelOption.TCP_NODELAY, true)
                    .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, CONNECT_TIMEOUT_MS)
                    .handler(new TunnelChannelInitializer(uri, port, sslContext))
                    .connect(uri.getHost(), port);
            future.addListener(result -> {
                synchronized (TunnelClient.this) {
                    if (result.isSuccess()) {
                        connectingChannel = future.channel();
                    } else {
                        connecting = false;
                        log.error("Không kết nối được ZTNA Server: {}", result.cause().getMessage());
                        failPending("Không kết nối được ZTNA Server");
                    }
                }
            });
        } catch (Exception e) {
            connecting = false;
            log.error("Lỗi kết nối: {}", e.getMessage());
            failPending("Không kết nối được ZTNA Server");
        }
    }

    public synchronized void onHandshakeComplete(Channel channel) {
        if (stopped || connectingChannel != channel) {
            channel.close();
            return;
        }
        currentChannel = channel;
        connectingChannel = null;
        connecting = false;
        log.info("Đã kết nối ZTNA Server");

        byte[] data;
        while ((data = pendingFrames.poll()) != null) {
            writeFrame(channel, data);
        }
    }

    /**
     * Tunnel mất: vé truy cập gắn với kết nối cũ nên đóng hết cổng local và stream,
     * báo lỗi cho các yêu cầu đang chờ. Lần bấm "Truy cập" sau sẽ kết nối lại.
     */
    public void onDisconnected(Channel channel) {
        boolean wasActive;
        synchronized (this) {
            wasActive = currentChannel == channel;
            if (wasActive) currentChannel = null;
            if (connectingChannel == channel) {
                connectingChannel = null;
                connecting = false;
            }
        }
        if (wasActive) log.warn("Mất kết nối với ZTNA Server");
        failPending(wasActive ? "Mất kết nối với ZTNA Server" : "Không bắt tay được với ZTNA Server");
        Factory.localServerRegistry.closeAll();
        Factory.streamRegistry.closeAll();
        Factory.clientOpenRegistry.closeAll();
    }

    private void failPending(String message) {
        pendingFrames.clear();
        for (PendingHttpRequest.Entry entry : Factory.pendingHttpRequest.drainAll()) {
            HttpResponses.error(entry.channel(), HttpResponseStatus.BAD_GATEWAY, message);
        }
        Factory.clientOpenRegistry.closeAll();
    }

    private void writeFrame(Channel channel, byte[] data) {
        if (channel == null || !channel.isActive()) return;
        channel.writeAndFlush(new BinaryWebSocketFrame(Unpooled.wrappedBuffer(data))).addListener(future -> {
            if (!future.isSuccess()) {
                log.warn("Gửi frame thất bại: {}", future.cause().getMessage());
            }
        });
    }

    public boolean isReady() {
        Channel ch = currentChannel;
        return ch != null && ch.isActive();
    }

    public synchronized void close() {
        stopped = true;
        pendingFrames.clear();
        if (currentChannel != null) currentChannel.close();
        if (connectingChannel != null) connectingChannel.close();
        currentChannel = null;
        connectingChannel = null;
        connecting = false;
    }
}
