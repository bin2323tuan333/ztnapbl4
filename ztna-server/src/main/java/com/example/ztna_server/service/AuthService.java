package com.example.ztna_server.service;

import com.example.ztna_server.dto.request.LoginRequest;
import com.example.ztna_server.dto.response.AuthResponse;
import com.example.ztna_server.dto.response.LoginResponse;
import com.example.ztna_server.entity.RefreshToken;
import com.example.ztna_server.entity.User;
import com.example.ztna_server.enums.TargetType;
import com.example.ztna_server.exception.AppException;
import com.example.ztna_server.exception.ErrorCode;
import com.example.ztna_server.repository.RefreshTokenRepository;
import com.example.ztna_server.repository.UserRepository;
import com.example.ztna_server.security.LoginAttemptService;
import com.example.ztna_server.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserService userService;
    private final UserRepository userRepository;
    private final JwtService jwtService;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenRepository refreshTokenRepository;
    private final AuditService auditService;
    private final LoginAttemptService loginAttemptService;

    private volatile String dummyHash;

    public AuthResponse login(LoginRequest request) {
        String ip = SecurityUtils.clientIp();
        String username = request.getUsername().trim();
        loginAttemptService.checkAllowed(username, ip);

        User user = userRepository.findByUsername(username).orElse(null);
        if (user == null) {
            // So mật khẩu với một hash giả để thời gian trả lời giống như khi user tồn tại
            passwordEncoder.matches(request.getPassword(), dummyHash());
            failLogin(null, username, ip, ErrorCode.INVALID_CREDENTIALS);
        }

        // Kiểm khoá trước khi so mật khẩu: tài khoản bị khoá luôn trả 403, kẻ dò không biết mật khẩu đúng hay sai
        if (!Boolean.TRUE.equals(user.getEnabled())) {
            failLogin(user, username, ip, ErrorCode.ACCOUNT_LOCKED);
        }

        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            failLogin(user, username, ip, ErrorCode.INVALID_CREDENTIALS);
        }

        loginAttemptService.onSuccess(username, ip);
        userService.updateLastLogin(user.getId());
        auditService.log(user.getId(), user.getUsername(), "LOGIN", TargetType.USER,
                user.getId().toString(), user.getUsername(), ip);

        String accessToken = jwtService.generateAccessToken(user);

        Optional<RefreshToken> existing = refreshTokenRepository.findByUserId(user.getId());
        if (existing.isPresent() && !jwtService.isTokenExpired(existing.get().getToken())) {
            return AuthResponse.builder()
                    .accessToken(accessToken)
                    .refreshToken(existing.get().getToken())
                    .build();
        }
        existing.ifPresent(refreshTokenRepository::delete);

        String refreshToken = jwtService.generateRefreshToken(user);
        refreshTokenRepository.save(RefreshToken.builder()
                .token(refreshToken)
                .expiredAt(jwtService.extractExpiration(refreshToken).toInstant())
                .user(user)
                .active(true)
                .build());

        return AuthResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .build();
    }

    private void failLogin(User user, String username, String ip, ErrorCode error) {
        loginAttemptService.onFailure(username, ip);
        auditService.log(
                user != null ? user.getId() : null,
                username,
                "LOGIN_FAILED",
                TargetType.USER,
                user != null ? user.getId().toString() : null,
                error == ErrorCode.ACCOUNT_LOCKED ? username + " (tài khoản bị khoá)" : username,
                ip
        );
        throw new AppException(error);
    }

    private String dummyHash() {
        if (dummyHash == null) {
            dummyHash = passwordEncoder.encode("dummy-password-for-timing");
        }
        return dummyHash;
    }

    /** Thu hồi refresh token đang dùng. Token không tồn tại thì bỏ qua: đăng xuất luôn thành công. */
    public void logoutByRefreshToken(String refreshTokenStr) {
        if (refreshTokenStr == null || refreshTokenStr.isBlank()) return;
        refreshTokenRepository.findByToken(refreshTokenStr).ifPresent(token -> {
            User user = token.getUser();
            refreshTokenRepository.delete(token);
            auditService.log(user.getId(), user.getUsername(), "LOGOUT", TargetType.USER,
                    user.getId().toString(), user.getUsername(), SecurityUtils.clientIp());
        });
    }

    public LoginResponse refresh(String refreshTokenStr) {
        RefreshToken dbToken = refreshTokenRepository.findByToken(refreshTokenStr)
                .orElseThrow(() -> new AppException(ErrorCode.INVALID_TOKEN));

        if (dbToken.getExpiredAt().isBefore(Instant.now())) {
            refreshTokenRepository.deleteById(dbToken.getId());
            throw new AppException(ErrorCode.REFRESH_TOKEN_EXPIRED);
        }

        User user = dbToken.getUser();
        if (!Boolean.TRUE.equals(user.getEnabled())) {
            throw new AppException(ErrorCode.ACCOUNT_LOCKED);
        }

        auditService.log(user.getId(), user.getUsername(), "REFRESH_TOKEN", TargetType.USER,
                user.getId().toString(), user.getUsername(), SecurityUtils.clientIp());
        return LoginResponse.builder()
                .accessToken(jwtService.generateAccessToken(user))
                .build();
    }
}
