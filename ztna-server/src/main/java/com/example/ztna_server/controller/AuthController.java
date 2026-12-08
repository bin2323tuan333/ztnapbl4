package com.example.ztna_server.controller;

import com.example.ztna_server.config.ZtnaProperties;
import com.example.ztna_server.dto.request.LoginRequest;
import com.example.ztna_server.dto.response.ApiResponse;
import com.example.ztna_server.dto.response.AuthResponse;
import com.example.ztna_server.dto.response.LoginResponse;
import com.example.ztna_server.exception.AppException;
import com.example.ztna_server.exception.ErrorCode;
import com.example.ztna_server.service.AuthService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {
    private static final String REFRESH_COOKIE = "refresh_token";

    private final AuthService authService;
    private final ZtnaProperties properties;

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<LoginResponse>> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletResponse httpResponse) {
        AuthResponse authResponse = authService.login(request);
        httpResponse.addHeader(HttpHeaders.SET_COOKIE,
                refreshCookie(authResponse.getRefreshToken(), Duration.ofDays(7)).toString());

        return ResponseEntity.ok(
                ApiResponse.<LoginResponse>builder()
                        .data(LoginResponse.builder().accessToken(authResponse.getAccessToken()).build())
                        .build()
        );
    }

    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<LoginResponse>> refresh(
            @CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken) {
        if (refreshToken == null) {
            throw new AppException(ErrorCode.INVALID_TOKEN);
        }
        return ResponseEntity.ok(
                ApiResponse.<LoginResponse>builder()
                        .data(authService.refresh(refreshToken))
                        .build()
        );
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken,
            HttpServletResponse httpResponse) {
        authService.logoutByRefreshToken(refreshToken);
        httpResponse.addHeader(HttpHeaders.SET_COOKIE, refreshCookie("", Duration.ZERO).toString());
        return ResponseEntity.noContent().build();
    }

    /**
     * Cookie refresh token chỉ gửi tới /api/v1/auth, JavaScript không đọc được (HttpOnly).
     * Bật TLS: frontend (http://...:3000) và API (https://...:443) khác scheme nên là khác site,
     * phải dùng SameSite=None kèm Secure thì trình duyệt mới gửi cookie. Tắt TLS: SameSite=Lax.
     */
    private ResponseCookie refreshCookie(String value, Duration maxAge) {
        boolean tls = properties.tls().enabled();
        return ResponseCookie.from(REFRESH_COOKIE, value)
                .httpOnly(true)
                .secure(tls)
                .sameSite(tls ? "None" : "Lax")
                .path("/api/v1/auth")
                .maxAge(maxAge)
                .build();
    }
}
