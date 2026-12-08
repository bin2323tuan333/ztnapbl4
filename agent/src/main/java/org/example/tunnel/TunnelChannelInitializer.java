package org.example.tunnel;

import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelPipeline;
import io.netty.channel.socket.SocketChannel;
import io.netty.handler.codec.http.DefaultHttpHeaders;
import io.netty.handler.codec.http.HttpClientCodec;
import io.netty.handler.codec.http.HttpObjectAggregator;
import io.netty.handler.codec.http.websocketx.WebSocketClientProtocolHandler;
import io.netty.handler.codec.http.websocketx.WebSocketFrameAggregator;
import io.netty.handler.codec.http.websocketx.WebSocketVersion;
import io.netty.handler.ssl.SslContext;
import io.netty.handler.timeout.IdleStateHandler;

import java.net.URI;
import java.util.concurrent.TimeUnit;

public class TunnelChannelInitializer extends ChannelInitializer<SocketChannel> {
    private static final int MAX_FRAME_SIZE = 1024 * 1024;

    private final URI uri;
    private final int port;
    private final SslContext sslContext;

    public TunnelChannelInitializer(URI uri, int port, SslContext sslContext) {
        this.uri = uri;
        this.port = port;
        this.sslContext = sslContext;
    }

    @Override
    protected void initChannel(SocketChannel ch) {
        ChannelPipeline p = ch.pipeline();
        if (sslContext != null) {
            p.addLast(sslContext.newHandler(ch.alloc(), uri.getHost(), port));
        }
        p.addLast(new IdleStateHandler(60, 30, 0, TimeUnit.SECONDS))
                .addLast(new HttpClientCodec())
                .addLast(new HttpObjectAggregator(MAX_FRAME_SIZE))
                .addLast(new WebSocketClientProtocolHandler(
                        uri, WebSocketVersion.V13, null, true, new DefaultHttpHeaders(), MAX_FRAME_SIZE))
                .addLast(new WebSocketFrameAggregator(MAX_FRAME_SIZE))
                .addLast(new TunnelHandler());
    }
}
