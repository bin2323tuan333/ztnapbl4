package org.example;

import io.netty.channel.EventLoopGroup;
import io.netty.channel.nio.NioEventLoopGroup;
import org.example.cache.ClientOpenRegistry;
import org.example.cache.PendingHttpRequest;
import org.example.cache.StreamRegistry;
import org.example.listener.LocalServerRegistry;
import org.example.tunnel.TunnelClient;

/** Nơi giữ các thành phần dùng chung của Agent. */
public final class Factory {
    public static AgentConfig agentConfig;
    public static StreamRegistry streamRegistry;
    public static PendingHttpRequest pendingHttpRequest;
    public static ClientOpenRegistry clientOpenRegistry;
    public static LocalServerRegistry localServerRegistry;
    public static TunnelClient tunnelClient;

    public static EventLoopGroup bossGroup;
    public static EventLoopGroup workerGroup;
    public static EventLoopGroup tunnelGroup;

    private Factory() {}

    public static void init(AgentConfig config) {
        agentConfig = config;

        bossGroup = new NioEventLoopGroup(1);
        workerGroup = new NioEventLoopGroup(2);
        tunnelGroup = new NioEventLoopGroup(1);

        streamRegistry = new StreamRegistry();
        pendingHttpRequest = PendingHttpRequest.getInstance();
        clientOpenRegistry = new ClientOpenRegistry();
        localServerRegistry = new LocalServerRegistry();

        tunnelClient = new TunnelClient();
    }

    public static void shutdown() {
        if (tunnelClient != null) tunnelClient.close();
        if (localServerRegistry != null) localServerRegistry.closeAll();
        if (tunnelGroup != null) tunnelGroup.shutdownGracefully();
        if (bossGroup != null) bossGroup.shutdownGracefully();
        if (workerGroup != null) workerGroup.shutdownGracefully();
    }
}
