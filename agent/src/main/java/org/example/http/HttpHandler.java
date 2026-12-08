package org.example.http;

import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.handler.codec.http.*;
import org.example.Factory;
import org.example.cache.PendingHttpRequest;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * Nhận yêu cầu {@code GET /open?appId=&type=} từ Portal (kèm JWT), gửi HTTP_ACCESS lên server
 * và chờ kết quả. Server cho phép thì Agent mở cổng local và trả về số cổng.
 */
public class HttpHandler extends SimpleChannelInboundHandler<FullHttpRequest> {

    private static final int RESPONSE_TIMEOUT_SEC = 20;

    @Override
    protected void channelRead0(ChannelHandlerContext ctx, FullHttpRequest req) {
        if (HttpMethod.OPTIONS.equals(req.method())) {
            HttpResponses.noContent(ctx.channel());
            return;
        }

        QueryStringDecoder query = new QueryStringDecoder(req.uri());
        if (!"/open".equals(query.path())) {
            HttpResponses.error(ctx.channel(), HttpResponseStatus.NOT_FOUND, "Chỉ hỗ trợ /open?appId=&type=");
            return;
        }
        String appId = param(query.parameters(), "appId");
        String appType = param(query.parameters(), "type");
        if (appId == null || appId.isBlank()) {
            HttpResponses.error(ctx.channel(), HttpResponseStatus.BAD_REQUEST, "Thiếu tham số appId");
            return;
        }

        String jwt = "";
        String authHeader = req.headers().get(HttpHeaderNames.AUTHORIZATION);
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            jwt = authHeader.substring(7);
        }

        String reqId = UUID.randomUUID().toString();
        Factory.pendingHttpRequest.put(reqId, ctx.channel(), appType, appId);
        Factory.tunnelClient.sendHttpAccess(reqId, appId, jwt);

        ctx.executor().schedule(() -> {
            PendingHttpRequest.Entry entry = Factory.pendingHttpRequest.remove(reqId);
            if (entry != null) {
                HttpResponses.error(entry.channel(), HttpResponseStatus.GATEWAY_TIMEOUT,
                        "ZTNA Server không phản hồi");
            }
        }, RESPONSE_TIMEOUT_SEC, TimeUnit.SECONDS);
    }

    private static String param(Map<String, List<String>> parameters, String key) {
        List<String> values = parameters.get(key);
        return values != null && !values.isEmpty() ? values.get(0) : null;
    }
}
