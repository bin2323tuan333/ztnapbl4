package org.example.http;

import io.netty.buffer.Unpooled;
import io.netty.channel.Channel;
import io.netty.channel.ChannelFutureListener;
import io.netty.handler.codec.http.*;
import io.netty.util.CharsetUtil;

/** Trả JSON cho Portal (kèm CORS) rồi đóng kết nối. */
public final class HttpResponses {

    private HttpResponses() {}

    public static void success(Channel channel, int port) {
        send(channel, HttpResponseStatus.OK, "{\"status\":\"success\",\"port\":" + port + "}");
    }

    public static void error(Channel channel, HttpResponseStatus status, String message) {
        send(channel, status, "{\"error\":\"" + escape(message) + "\"}");
    }

    public static void noContent(Channel channel) {
        FullHttpResponse response = new DefaultFullHttpResponse(HttpVersion.HTTP_1_1, HttpResponseStatus.NO_CONTENT);
        addCors(response);
        channel.writeAndFlush(response).addListener(ChannelFutureListener.CLOSE);
    }

    private static void send(Channel channel, HttpResponseStatus status, String json) {
        if (channel == null || !channel.isActive()) return;
        FullHttpResponse response = new DefaultFullHttpResponse(
                HttpVersion.HTTP_1_1, status, Unpooled.copiedBuffer(json, CharsetUtil.UTF_8));
        response.headers().set(HttpHeaderNames.CONTENT_TYPE, "application/json; charset=UTF-8");
        response.headers().setInt(HttpHeaderNames.CONTENT_LENGTH, response.content().readableBytes());
        addCors(response);
        channel.writeAndFlush(response).addListener(ChannelFutureListener.CLOSE);
    }

    private static void addCors(FullHttpResponse response) {
        response.headers().set(HttpHeaderNames.ACCESS_CONTROL_ALLOW_ORIGIN, "*");
        response.headers().set(HttpHeaderNames.ACCESS_CONTROL_ALLOW_HEADERS, "Authorization, Content-Type");
        response.headers().set(HttpHeaderNames.ACCESS_CONTROL_ALLOW_METHODS, "GET, OPTIONS");
    }

    static String escape(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length() + 8);
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
                }
            }
        }
        return sb.toString();
    }
}
