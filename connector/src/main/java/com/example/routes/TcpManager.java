package com.example.routes;

import io.netty.channel.Channel;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Bảng streamId → kết nối TCP đang mở tới tài nguyên. */
public class TcpManager {
    private static final TcpManager INSTANCE = new TcpManager();

    private final Map<String, Channel> sessions = new ConcurrentHashMap<>();

    private TcpManager() {}

    public static TcpManager getInstance() {
        return INSTANCE;
    }

    public Channel getChannel(String streamId) {
        return sessions.get(streamId);
    }

    public void add(String streamId, Channel channel) {
        sessions.put(streamId, channel);
    }

    /** Gỡ stream khỏi bảng; trả về kênh nếu stream còn trong bảng (chưa bị gỡ trước đó). */
    public Channel remove(String streamId) {
        return sessions.remove(streamId);
    }

    public List<String> streamIds() {
        return new ArrayList<>(sessions.keySet());
    }
}
