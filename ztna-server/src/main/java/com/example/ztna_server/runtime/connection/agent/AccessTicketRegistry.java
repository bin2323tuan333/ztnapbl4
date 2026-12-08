package com.example.ztna_server.runtime.connection.agent;

import io.netty.channel.Channel;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Vé truy cập cấp cho Agent sau khi HTTP_ACCESS xác thực JWT và kiểm quyền thành công.
 * Một Agent có thể được nhiều người dùng chung, nên danh tính gắn với từng vé chứ không với kết nối:
 * vé → (userId, resourceId, kênh Agent đã nhận vé). Mỗi RESOURCE_ACCESS phải gửi kèm vé.
 * Vé chỉ dùng trên đúng kênh đã nhận, hết hạn sau TTL và bị huỷ khi kênh đóng.
 */
@Component
public class AccessTicketRegistry {

    public static final Duration TTL = Duration.ofHours(8);

    public record AccessTicket(String ticket, String userId, String resourceId, Channel agentChannel, Instant issuedAt) {
        public boolean isExpired(Instant now) {
            return issuedAt.plus(TTL).isBefore(now);
        }
    }

    private final Map<String, AccessTicket> byTicket = new ConcurrentHashMap<>();

    public AccessTicket issue(String userId, String resourceId, Channel agentChannel) {
        AccessTicket t = new AccessTicket(UUID.randomUUID().toString(), userId, resourceId, agentChannel, Instant.now());
        byTicket.put(t.ticket(), t);
        return t;
    }

    /** Vé còn hiệu lực, hoặc null nếu không có / đã hết hạn. */
    public AccessTicket get(String ticket) {
        if (ticket == null || ticket.isBlank()) return null;
        AccessTicket t = byTicket.get(ticket);
        if (t != null && t.isExpired(Instant.now())) {
            byTicket.remove(ticket);
            return null;
        }
        return t;
    }

    public void removeByChannel(Channel agentChannel) {
        byTicket.values().removeIf(t -> t.agentChannel() == agentChannel);
    }

    public void removeExpired() {
        Instant now = Instant.now();
        byTicket.values().removeIf(t -> t.isExpired(now));
    }

    public int size() {
        return byTicket.size();
    }
}
