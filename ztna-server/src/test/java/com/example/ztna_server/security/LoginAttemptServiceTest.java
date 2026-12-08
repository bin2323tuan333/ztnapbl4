package com.example.ztna_server.security;

import com.example.ztna_server.exception.AppException;
import com.example.ztna_server.exception.ErrorCode;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LoginAttemptServiceTest {

    @Test
    void saiNamLanThiKhoaTheoTenDangNhap() {
        LoginAttemptService service = new LoginAttemptService();
        for (int i = 0; i < LoginAttemptService.MAX_FAILS_PER_USER - 1; i++) {
            service.onFailure("alice", "10.0.0.1");
            assertDoesNotThrow(() -> service.checkAllowed("alice", "10.0.0.1"));
        }
        service.onFailure("Alice", "10.0.0.2");

        AppException ex = assertThrows(AppException.class, () -> service.checkAllowed("ALICE", "10.0.0.3"));
        assertEquals(ErrorCode.TOO_MANY_LOGIN_ATTEMPTS, ex.getErrorCode());
        assertDoesNotThrow(() -> service.checkAllowed("bob", "10.0.0.3"));
    }

    @Test
    void doNhieuTaiKhoanTuMotIpThiKhoaIp() {
        LoginAttemptService service = new LoginAttemptService();
        for (int i = 0; i < LoginAttemptService.MAX_FAILS_PER_IP; i++) {
            service.onFailure("user" + i, "10.0.0.9");
        }
        assertThrows(AppException.class, () -> service.checkAllowed("nguoi-khac", "10.0.0.9"));
        assertDoesNotThrow(() -> service.checkAllowed("nguoi-khac", "10.0.0.10"));
    }

    @Test
    void dangNhapDungThiXoaDemCuaTaiKhoan() {
        LoginAttemptService service = new LoginAttemptService();
        for (int i = 0; i < LoginAttemptService.MAX_FAILS_PER_USER - 1; i++) {
            service.onFailure("carol", "10.0.0.1");
        }
        service.onSuccess("carol", "10.0.0.1");
        service.onFailure("carol", "10.0.0.1");
        assertDoesNotThrow(() -> service.checkAllowed("carol", "10.0.0.1"));
    }
}
