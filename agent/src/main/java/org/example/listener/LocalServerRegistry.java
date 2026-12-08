package org.example.listener;

import java.util.ArrayList;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Các cổng local đang mở, để đóng hết khi tunnel mất hoặc Agent tắt. */
public class LocalServerRegistry {
    private final Set<LocalServer> servers = ConcurrentHashMap.newKeySet();

    void add(LocalServer server) {
        servers.add(server);
    }

    void remove(LocalServer server) {
        servers.remove(server);
    }

    public void closeAll() {
        for (LocalServer server : new ArrayList<>(servers)) {
            server.close();
        }
    }
}
