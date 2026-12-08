package org.example.listener;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import org.example.Factory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Một kết nối của ứng dụng người dùng vào cổng local.
 * Khi kết nối mở: gửi RESOURCE_ACCESS kèm vé; dữ liệu đến trước khi có streamId thì được đệm lại.
 */
public class LocalHandler extends SimpleChannelInboundHandler<ByteBuf> {
    private static final Logger log = LoggerFactory.getLogger(LocalHandler.class);

    private final LocalServer server;
    private final String reqId = UUID.randomUUID().toString();
    private final List<ByteBuf> pendingBuf = new ArrayList<>();

    private String streamId;
    private ChannelHandlerContext ctx;

    public LocalHandler(LocalServer server) {
        this.server = server;
    }

    @Override
    public void channelActive(ChannelHandlerContext ctx) {
        this.ctx = ctx;
        server.onConnectionOpened();
        Factory.clientOpenRegistry.put(reqId, ctx.channel());
        Factory.tunnelClient.sendResourceAccess(reqId, server.getResourceId(), server.getTicket());
    }

    @Override
    protected void channelRead0(ChannelHandlerContext ctx, ByteBuf buf) {
        if (!buf.isReadable()) return;

        if (streamId == null) {
            pendingBuf.add(buf.retain());
            return;
        }
        if (!Factory.tunnelClient.sendStreamData(streamId, ByteBufUtil.getBytes(buf))) {
            ctx.close();
        }
    }

    /** Server đã cấp stream: đăng ký và gửi phần dữ liệu đã đệm. */
    public void onAccessSuccess(String streamId) {
        this.streamId = streamId;
        Factory.streamRegistry.register(streamId, ctx.channel());
        try {
            for (ByteBuf buf : pendingBuf) {
                if (!Factory.tunnelClient.sendStreamData(streamId, ByteBufUtil.getBytes(buf))) {
                    ctx.close();
                    break;
                }
            }
        } finally {
            releasePendingBuffers();
        }
    }

    /**
     * Server/Connector từ chối mở stream. Client là trình duyệt thì trả trang lỗi 502 có lý do;
     * client khác (ssh, mysql) thì đóng kết nối để client tự báo lỗi.
     */
    public void onAccessDenied(String reason) {
        String msg = (reason == null || reason.isBlank()) ? "Không thể kết nối tới ứng dụng" : reason;
        log.warn("Server từ chối mở stream: {}", msg);
        if (ctx == null || !ctx.channel().isActive()) {
            releasePendingBuffers();
            return;
        }
        boolean http = looksLikeHttpRequest();
        releasePendingBuffers();
        if (http) {
            String html = "<!doctype html><html><head><meta charset=\"utf-8\"><title>ZTNA - Không truy cập được</title></head>"
                    + "<body style=\"font-family:sans-serif;max-width:560px;margin:60px auto\">"
                    + "<h2>Không truy cập được ứng dụng</h2><p>" + escapeHtml(msg) + "</p>"
                    + "<p style=\"color:#666\">Hãy đóng tab này và thử lại từ Portal, hoặc liên hệ quản trị viên.</p></body></html>";
            byte[] body = html.getBytes(StandardCharsets.UTF_8);
            String head = "HTTP/1.1 502 Bad Gateway\r\nContent-Type: text/html; charset=utf-8\r\n"
                    + "Content-Length: " + body.length + "\r\nConnection: close\r\n\r\n";
            ctx.writeAndFlush(Unpooled.wrappedBuffer(head.getBytes(StandardCharsets.US_ASCII), body))
                    .addListener(ChannelFutureListener.CLOSE);
        } else {
            ctx.close();
        }
    }

    private boolean looksLikeHttpRequest() {
        if (pendingBuf.isEmpty()) return false;
        ByteBuf first = pendingBuf.get(0);
        int n = Math.min(first.readableBytes(), 8);
        String start = first.toString(first.readerIndex(), n, StandardCharsets.US_ASCII);
        for (String m : new String[]{"GET ", "POST ", "PUT ", "HEAD ", "DELETE ", "OPTIONS ", "PATCH "}) {
            if (start.startsWith(m)) return true;
        }
        return false;
    }

    private static String escapeHtml(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    @Override
    public void channelInactive(ChannelHandlerContext ctx) {
        server.onConnectionClosed();
        Factory.clientOpenRegistry.remove(reqId);
        releasePendingBuffers();
        if (streamId != null && Factory.streamRegistry.remove(streamId) != null) {
            Factory.tunnelClient.sendStreamClose(streamId);
        }
    }

    private void releasePendingBuffers() {
        for (ByteBuf buf : pendingBuf) {
            if (buf.refCnt() > 0) buf.release();
        }
        pendingBuf.clear();
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
        if (!(cause instanceof IOException)) {
            log.warn("Lỗi kết nối local: {}", cause.getMessage());
        }
        ctx.close();
    }
}
