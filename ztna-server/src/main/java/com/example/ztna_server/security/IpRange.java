package com.example.ztna_server.security;

import java.math.BigInteger;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.List;

/**
 * Dải IP dạng CIDR (192.168.1.0/24) hoặc một IP đơn (10.0.0.5). Hỗ trợ IPv4 và IPv6.
 * Dùng cho điều kiện "chỉ cho truy cập từ dải IP" của rule.
 */
public record IpRange(byte[] network, int prefixLength) {

    /** Tách danh sách "a/b, c, d/e". Chuỗi rỗng trả danh sách rỗng (không giới hạn IP). */
    public static List<IpRange> parseList(String text) {
        List<IpRange> ranges = new ArrayList<>();
        if (text == null || text.isBlank()) return ranges;
        for (String part : text.split("[,;\\s]+")) {
            if (!part.isBlank()) ranges.add(parse(part.trim()));
        }
        return ranges;
    }

    public static IpRange parse(String cidr) {
        String[] parts = cidr.split("/", -1);
        if (parts.length > 2 || !looksLikeIp(parts[0])) {
            throw new IllegalArgumentException("Dải IP không hợp lệ: " + cidr);
        }
        byte[] addr = toBytes(parts[0]);
        int maxBits = addr.length * 8;
        int prefix = maxBits;
        if (parts.length == 2) {
            try {
                prefix = Integer.parseInt(parts[1]);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Độ dài prefix không hợp lệ: " + cidr);
            }
            if (prefix < 0 || prefix > maxBits) {
                throw new IllegalArgumentException("Độ dài prefix không hợp lệ: " + cidr);
            }
        }
        return new IpRange(addr, prefix);
    }

    public boolean contains(String ip) {
        if (ip == null || !looksLikeIp(ip)) return false;
        byte[] addr = toBytes(ip);
        if (addr.length != network.length) return false;
        int maxBits = addr.length * 8;
        BigInteger mask = prefixLength == 0
                ? BigInteger.ZERO
                : BigInteger.ONE.shiftLeft(maxBits).subtract(BigInteger.ONE)
                        .shiftRight(maxBits - prefixLength).shiftLeft(maxBits - prefixLength);
        return new BigInteger(1, addr).and(mask).equals(new BigInteger(1, network).and(mask));
    }

    /** IP khớp ít nhất một dải trong danh sách. Danh sách rỗng nghĩa là không giới hạn. */
    public static boolean anyContains(List<IpRange> ranges, String ip) {
        return ranges.isEmpty() || ranges.stream().anyMatch(r -> r.contains(ip));
    }

    private static boolean looksLikeIp(String s) {
        // Chỉ nhận chữ số, a-f, dấu chấm và hai chấm để InetAddress không đi tra DNS
        return !s.isEmpty() && s.matches("[0-9a-fA-F.:]+");
    }

    private static byte[] toBytes(String ip) {
        try {
            byte[] b = InetAddress.getByName(ip).getAddress();
            // IPv4 viết dạng IPv6 (::ffff:1.2.3.4) thì đưa về 4 byte
            if (b.length == 16 && isV4Mapped(b)) {
                return new byte[]{b[12], b[13], b[14], b[15]};
            }
            return b;
        } catch (Exception e) {
            throw new IllegalArgumentException("IP không hợp lệ: " + ip);
        }
    }

    private static boolean isV4Mapped(byte[] b) {
        for (int i = 0; i < 10; i++) if (b[i] != 0) return false;
        return b[10] == (byte) 0xff && b[11] == (byte) 0xff;
    }
}
