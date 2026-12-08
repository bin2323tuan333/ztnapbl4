package org.example.cache;

import io.netty.channel.Channel;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Kết nối local đã gửi RESOURCE_ACCESS và đang chờ server cấp stream (reqId → kênh local). */
public class ClientOpenRegistry {
    private final Map<String, Channel> channels = new ConcurrentHashMap<>();

    public void put(String reqId, Channel channel) {
        channels.put(reqId, channel);
    }

    public Channel remove(String reqId) {
        return channels.remove(reqId);
    }

    public Channel get(String reqId) {
        return channels.get(reqId);
    }

    public void closeAll() {
        channels.values().forEach(Channel::close);
        channels.clear();
    }
}
