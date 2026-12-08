package com.example.ztna_server;

import com.example.ztna_server.config.ZtnaProperties;
import com.example.ztna_server.netty.AgentWsHandler;
import com.example.ztna_server.netty.ConnectorWsHandler;
import com.example.ztna_server.netty.WsKeepAliveHandler;
import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.handler.codec.http.HttpObjectAggregator;
import io.netty.handler.codec.http.HttpServerCodec;
import io.netty.handler.codec.http.websocketx.WebSocketServerProtocolHandler;
import io.netty.handler.ssl.SslContext;
import io.netty.handler.ssl.SslContextBuilder;
import io.netty.handler.timeout.IdleStateHandler;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.io.File;
import java.net.InetSocketAddress;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * Mở hai cổng WebSocket bằng Netty (song song với REST API của Spring):
 * cổng Connector (mặc định 8443, đường dẫn /connector) và cổng Agent (mặc định 9443, đường dẫn /app).
 * Khi bật TLS, cả hai cổng chạy WSS bằng cùng chứng chỉ với REST.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ZTNAServerBootstrap {
    private static final int MAX_FRAME_SIZE = 1024 * 1024;

    private final ObjectProvider<ConnectorWsHandler> connectorHandlerProvider;
    private final ObjectProvider<AgentWsHandler> agentHandlerProvider;
    private final ZtnaProperties properties;

    private EventLoopGroup bossGroup;
    private EventLoopGroup workerGroup;
    private Channel connectorChannel;
    private Channel agentChannel;

    @PostConstruct
    public void start() throws Exception {
        bossGroup = new NioEventLoopGroup(1);
        workerGroup = new NioEventLoopGroup();
        SslContext sslContext = buildSslContext();

        connectorChannel = bind(properties.connectorPort(), "/connector", sslContext, connectorHandlerProvider::getObject);
        agentChannel = bind(properties.agentPort(), "/app", sslContext, agentHandlerProvider::getObject);
        String scheme = sslContext != null ? "wss" : "ws";
        log.info("[Server] Connector: {}://<ip>:{}/connector, Agent: {}://<ip>:{}/app",
                scheme, port(connectorChannel), scheme, port(agentChannel));
    }

    private SslContext buildSslContext() throws Exception {
        ZtnaProperties.Tls tls = properties.tls();
        if (!tls.enabled()) {
            log.warn("[Server] TLS đang tắt: dữ liệu giữa Agent, Server, Connector đi dạng rõ");
            return null;
        }
        return SslContextBuilder.forServer(new File(tls.certFile()), new File(tls.keyFile())).build();
    }

    private Channel bind(int port, String path, SslContext sslContext, Supplier<ChannelHandler> handler)
            throws InterruptedException {
        ServerBootstrap b = new ServerBootstrap();
        b.group(bossGroup, workerGroup)
                .channel(NioServerSocketChannel.class)
                .childHandler(new ChannelInitializer<SocketChannel>() {
                    @Override
                    protected void initChannel(SocketChannel ch) {
                        if (sslContext != null) {
                            ch.pipeline().addLast(sslContext.newHandler(ch.alloc()));
                        }
                        ch.pipeline()
                                .addLast(new IdleStateHandler(60, 30, 0, TimeUnit.SECONDS))
                                .addLast(new HttpServerCodec())
                                .addLast(new HttpObjectAggregator(65536))
                                .addLast(new WebSocketServerProtocolHandler(path, null, true, MAX_FRAME_SIZE, false, true))
                                .addLast(new WsKeepAliveHandler())
                                .addLast(handler.get());
                    }
                });
        return b.bind(port).sync().channel();
    }

    private static int port(Channel channel) {
        return ((InetSocketAddress) channel.localAddress()).getPort();
    }

    @PreDestroy
    public void stop() {
        if (connectorChannel != null) connectorChannel.close();
        if (agentChannel != null) agentChannel.close();
        if (bossGroup != null) bossGroup.shutdownGracefully();
        if (workerGroup != null) workerGroup.shutdownGracefully();
        log.info("[Server] Đã dừng các cổng WebSocket");
    }
}
