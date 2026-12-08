package com.example.ztna_server.security;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class IpRangeTest {

    @Test
    void cidrIpv4ChuaDungDiaChi() {
        IpRange lan = IpRange.parse("192.168.1.0/24");
        assertTrue(lan.contains("192.168.1.1"));
        assertTrue(lan.contains("192.168.1.255"));
        assertFalse(lan.contains("192.168.2.1"));
        assertFalse(lan.contains("10.0.0.1"));
    }

    @Test
    void diaChiDonLeLaPrefix32() {
        IpRange one = IpRange.parse("10.0.0.5");
        assertTrue(one.contains("10.0.0.5"));
        assertFalse(one.contains("10.0.0.6"));
    }

    @Test
    void ipv6VaIpv4MappedDuocHoTro() {
        assertTrue(IpRange.parse("::1/128").contains("::1"));
        assertTrue(IpRange.parse("fe80::/10").contains("fe80::1234"));
        assertTrue(IpRange.parse("127.0.0.0/8").contains("::ffff:127.0.0.1"));
    }

    @Test
    void danhSachRongNghiaLaMoiDiaChi() {
        assertTrue(IpRange.anyContains(IpRange.parseList(null), "1.2.3.4"));
        assertTrue(IpRange.anyContains(IpRange.parseList("  "), "1.2.3.4"));
    }

    @Test
    void danhSachNhieuDai() {
        List<IpRange> ranges = IpRange.parseList("192.168.1.0/24, 10.0.0.0/8");
        assertTrue(IpRange.anyContains(ranges, "10.20.30.40"));
        assertTrue(IpRange.anyContains(ranges, "192.168.1.9"));
        assertFalse(IpRange.anyContains(ranges, "172.16.0.1"));
        assertFalse(IpRange.anyContains(ranges, null));
    }

    @Test
    void cidrSaiBiTuChoi() {
        assertThrows(IllegalArgumentException.class, () -> IpRange.parse("192.168.1.0/33"));
        assertThrows(IllegalArgumentException.class, () -> IpRange.parse("abc"));
        assertThrows(IllegalArgumentException.class, () -> IpRange.parse("example.com"));
    }
}
