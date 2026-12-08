package com.example.ztna_server.protocol;

/**
 * Frame nhị phân gửi trong BinaryWebSocketFrame giữa Agent, Server và Connector.
 * <pre>
 * [1B type][payload]
 *
 * type (xem FrameType):
 *   0x01 CONNECT           Server → Connector  [1B idLen][streamId][1B appLen][appId]
 *   0x02 DATA              hai chiều           [1B idLen][streamId][4B len][data]
 *   0x03 CLOSE             hai chiều           [1B idLen][streamId][1B reason]
 *   0x04 CONNECT_ACK       Connector → Server  [1B idLen][streamId][1B status][4B len][reason]
 *   0x05 RESOURCE_ACCESS   Agent → Server      [4B len][reqId][4B len][appId][4B len][ticket]
 *   0x06 RESOURCE_RESPONSE Server → Agent      [4B len][reqId][4B len][streamId][1B status][4B len][reason]
 *   0x07 ROUTING_REQUEST   Connector → Server  [4B len][token]
 *   0x08 ROUTING_RESPONSE  Server → Connector  danh sách ứng dụng (id, name, host, port)
 *   0x09 HTTP_ACCESS       Agent → Server      [4B len][reqId][4B len][appId][4B len][jwt]
 *   0x0A HTTP_RESPONSE     Server → Agent      [4B len][reqId][4B len][ticket][1B status][4B len][reason]
 * </pre>
 * Mỗi lớp con chỉ mã hoá / giải mã phần payload.
 */
public abstract class Frame {
    protected byte header;

    public Frame(byte header) {
        this.header = header;
    }

    public byte getHeader() {
        return header;
    }

    public void decode(byte[] data) {
        this.header = data[0];
        byte[] tmp = new byte[data.length - 1];
        for (int i = 1; i < data.length; i++)
            tmp[i-1] = data[i];
        this.decodePayload(tmp);
    }

    public byte[] encode() {
        byte[] payload = this.encodePayload();
        byte[] tmp = new byte[payload.length + 1];
        tmp[0] = this.header;
        for (int i = 0; i < payload.length; i++)
            tmp[i + 1] = payload[i];
        return tmp;
    }

    protected abstract void decodePayload(byte[] data);
    protected abstract byte[] encodePayload();
}
