package com.example.ztna_server.runtime;

import com.example.ztna_server.protocol.frames.DataFrame;
import com.example.ztna_server.runtime.relay.RelayEngine;
import com.example.ztna_server.runtime.relay.RelayResult;
import com.example.ztna_server.runtime.session.SessionContext;
import com.example.ztna_server.runtime.session.SessionManager;
import com.example.ztna_server.runtime.session.SessionState;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.handler.codec.http.websocketx.BinaryWebSocketFrame;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Dữ liệu chỉ được chuyển khi frame đến từ đúng kênh sở hữu stream (chống chèn dữ liệu vào phiên người khác). */
class RelayEngineTest {

    private final SessionManager sessionManager = new SessionManager();
    private final RelayEngine relay = new RelayEngine(sessionManager);

    private final EmbeddedChannel agent = new EmbeddedChannel();
    private final EmbeddedChannel connector = new EmbeddedChannel();
    private final EmbeddedChannel otherAgent = new EmbeddedChannel();

    private void openSession(String streamId) {
        sessionManager.add(SessionContext.builder()
                .streamId(streamId).userId("u1").connectorId("c1").resourceId("r1")
                .agentChannel(agent).connectorChannel(connector)
                .clientIp("127.0.0.1").state(SessionState.ACTIVE)
                .build());
    }

    @Test
    void chuyenDuLieuTuDungAgentSangConnector() {
        openSession("s1");
        RelayResult result = relay.forwardToConnector(new DataFrame("s1", new byte[]{1, 2, 3}), agent);

        assertEquals(RelayResult.SUCCESS, result);
        BinaryWebSocketFrame out = connector.readOutbound();
        assertNotNull(out, "Connector phải nhận được frame");
        out.release();
        assertEquals(3, sessionManager.get("s1").getBytesToConnector());
    }

    @Test
    void tuChoiFrameTuKenhKhongSoHuuStream() {
        openSession("s2");
        RelayResult result = relay.forwardToConnector(new DataFrame("s2", new byte[]{9}), otherAgent);

        assertEquals(RelayResult.INVALID_FRAME, result);
        assertNull(connector.readOutbound(), "Không được chuyển dữ liệu của kênh lạ");
    }

    @Test
    void streamKhongTonTai() {
        assertEquals(RelayResult.SESSION_NOT_FOUND,
                relay.forwardToAgent(new DataFrame("khong-co", new byte[]{1}), connector));
    }
}
