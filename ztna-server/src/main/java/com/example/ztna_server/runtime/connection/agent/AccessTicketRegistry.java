package com.example.ztna_server.runtime.connection.agent;

import io.netty.channel.Channel;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class AccessTicketRegistry {

    public record AccessTicket(String ticket, String userId, String resourceId, Channel agentChannel, Instant issuedAt) {}

    private final Map<String, AccessTicket> byTicket = new ConcurrentHashMap<>();

    public AccessTicket issue(String userId, String resourceId, Channel agentChannel) {
        String ticket = UUID.randomUUID().toString();
        AccessTicket t = new AccessTicket(ticket, userId, resourceId, agentChannel, Instant.now());
        byTicket.put(ticket, t);
        return t;
    }

    public AccessTicket get(String ticket) {
        if (ticket == null || ticket.isBlank()) return null;
        return byTicket.get(ticket);
    }

    public void removeByChannel(Channel agentChannel) {
        byTicket.values().removeIf(t -> t.agentChannel() == agentChannel);
    }

    public int size() {
        return byTicket.size();
    }
}
