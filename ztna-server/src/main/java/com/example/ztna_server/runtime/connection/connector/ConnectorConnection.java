package com.example.ztna_server.runtime.connection.connector;

import io.netty.channel.Channel;

import java.net.InetSocketAddress;
import java.time.Instant;

/** Kết nối WebSocket đang mở của một Connector. */
public final class ConnectorConnection {

    private final String connectionId;
    private final String connectorId;
    private final Channel channel;
    private final Instant connectedAt = Instant.now();

    public ConnectorConnection(String connectionId, String connectorId, Channel channel) {
        this.connectionId = connectionId;
        this.connectorId = connectorId;
        this.channel = channel;
    }

    public boolean isActive() {
        return channel.isActive();
    }

    public String getConnectionId() {
        return connectionId;
    }

    public String getConnectorId() {
        return connectorId;
    }

    public Channel getChannel() {
        return channel;
    }

    public Instant getConnectedAt() {
        return connectedAt;
    }

    public String getRemoteIp() {
        if (channel.remoteAddress() instanceof InetSocketAddress isa && isa.getAddress() != null) {
            return isa.getAddress().getHostAddress();
        }
        return null;
    }
}
