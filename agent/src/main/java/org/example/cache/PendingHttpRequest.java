package org.example.cache;

import io.netty.channel.Channel;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Các yêu cầu /open của Portal đang chờ server trả lời (HTTP_RESPONSE). */
public class PendingHttpRequest {
    private static final PendingHttpRequest INSTANCE = new PendingHttpRequest();

    public record Entry(Channel channel, String type, String resourceId) {}

    private final Map<String, Entry> entries = new ConcurrentHashMap<>();

    private PendingHttpRequest() {}

    public static PendingHttpRequest getInstance() {
        return INSTANCE;
    }

    public void put(String requestId, Channel channel, String type, String resourceId) {
        entries.put(requestId, new Entry(channel, type != null ? type.toLowerCase() : "web", resourceId));
    }

    public Entry remove(String requestId) {
        return entries.remove(requestId);
    }

    public List<Entry> drainAll() {
        List<Entry> all = new ArrayList<>();
        for (String id : new ArrayList<>(entries.keySet())) {
            Entry e = entries.remove(id);
            if (e != null) all.add(e);
        }
        return all;
    }
}
