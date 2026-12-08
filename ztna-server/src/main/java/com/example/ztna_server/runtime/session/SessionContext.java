package com.example.ztna_server.runtime.session;

import io.netty.channel.Channel;
import lombok.AllArgsConstructor;
import lombok.Builder;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicLong;

/** Một phiên (stream) đang mở: một kết nối TCP của người dùng đi qua Agent → Server → Connector → ứng dụng. */
@Builder
@AllArgsConstructor
public class SessionContext {

    private final String streamId;
    private final String userId;
    private final String connectorId;
    private final String resourceId;
    private final Channel agentChannel;
    private final Channel connectorChannel;
    /** IP máy người dùng (địa chỉ kết nối của Agent tới Server), dùng để kiểm lại điều kiện dải IP của rule. */
    private final String clientIp;
    @Builder.Default
    private final Instant openedAt = Instant.now();

    private final AtomicLong bytesToConnector = new AtomicLong();
    private final AtomicLong bytesToAgent = new AtomicLong();

    private volatile SessionState state;
    private volatile String closeReason;

    public boolean isActive()     { return state == SessionState.ACTIVE; }
    public boolean isTerminated() { return state == SessionState.CLOSED || state == SessionState.FAILED; }

    public synchronized boolean close(SessionState finalState, String reason) {
        if (isTerminated()) return false;
        if (finalState != SessionState.CLOSED && finalState != SessionState.FAILED) {
            throw new IllegalArgumentException("finalState must be CLOSED or FAILED");
        }
        this.state = finalState;
        this.closeReason = reason;
        return true;
    }

    public void addBytesToConnector(int n) { bytesToConnector.addAndGet(n); }
    public void addBytesToAgent(int n)     { bytesToAgent.addAndGet(n); }

    public String getStreamId()            { return streamId; }
    public String getUserId()              { return userId; }
    public String getConnectorId()         { return connectorId; }
    public String getResourceId()          { return resourceId; }
    public Channel getAgentChannel()       { return agentChannel; }
    public Channel getConnectorChannel()   { return connectorChannel; }
    public String getClientIp()            { return clientIp; }
    public Instant getOpenedAt()           { return openedAt; }
    public long getBytesToConnector()      { return bytesToConnector.get(); }
    public long getBytesToAgent()          { return bytesToAgent.get(); }
    public SessionState getState()         { return state; }
    public String getCloseReason()         { return closeReason; }

    @Override
    public String toString() {
        return "SessionContext{streamId='" + streamId + "', userId='" + userId + "', connectorId='" + connectorId
                + "', resourceId='" + resourceId + "', clientIp='" + clientIp + "', state=" + state
                + (closeReason != null ? ", closeReason='" + closeReason + "'" : "") + '}';
    }
}
