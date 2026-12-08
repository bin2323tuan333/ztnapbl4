package com.example.ztna_server.service;

import org.junit.jupiter.api.Test;

import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.*;

class RuleTimeWindowTest {

    private static LocalTime t(String s) {
        return LocalTime.parse(s);
    }

    @Test
    void khongDatKhungGioThiLuonDuoc() {
        assertTrue(RuleService.inTimeWindow(null, null, t("03:00")));
        assertTrue(RuleService.inTimeWindow(t("08:00"), null, t("03:00")));
    }

    @Test
    void khungGioTrongNgay() {
        assertTrue(RuleService.inTimeWindow(t("08:00"), t("17:00"), t("08:00")));
        assertTrue(RuleService.inTimeWindow(t("08:00"), t("17:00"), t("12:30")));
        assertFalse(RuleService.inTimeWindow(t("08:00"), t("17:00"), t("17:00")));
        assertFalse(RuleService.inTimeWindow(t("08:00"), t("17:00"), t("07:59")));
    }

    @Test
    void khungGioQuaDem() {
        assertTrue(RuleService.inTimeWindow(t("22:00"), t("06:00"), t("23:30")));
        assertTrue(RuleService.inTimeWindow(t("22:00"), t("06:00"), t("05:59")));
        assertFalse(RuleService.inTimeWindow(t("22:00"), t("06:00"), t("12:00")));
    }
}
