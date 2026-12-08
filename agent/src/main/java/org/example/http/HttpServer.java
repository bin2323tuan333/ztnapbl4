package org.example.http;

import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import org.example.Factory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** HTTP server chỉ nghe trên 127.0.0.1 để Portal trên cùng máy gọi. */
public class HttpServer {
    private static final Logger log = LoggerFactory.getLogger(HttpServer.class);

    private final int port;

    public HttpServer(int port) {
        this.port = port;
    }

    public void start() throws InterruptedException {
        ServerBootstrap b = new ServerBootstrap();
        b.group(Factory.bossGroup, Factory.workerGroup)
                .channel(NioServerSocketChannel.class)
                .childHandler(new HttpServerInitializer());
        b.bind("127.0.0.1", port).sync();
        log.info("Agent đang nghe tại http://127.0.0.1:{}", port);
    }
}
