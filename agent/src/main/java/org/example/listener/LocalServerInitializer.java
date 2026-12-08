package org.example.listener;

import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelOption;
import io.netty.channel.socket.SocketChannel;

public class LocalServerInitializer extends ChannelInitializer<SocketChannel> {
    private final LocalServer server;

    public LocalServerInitializer(LocalServer server) {
        this.server = server;
    }

    @Override
    protected void initChannel(SocketChannel ch) {
        ch.config().setOption(ChannelOption.TCP_NODELAY, true);
        ch.pipeline().addLast(new LocalHandler(server));
    }
}
