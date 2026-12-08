package com.example.ztna_server.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum ErrorCode {
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "AUTH_001", "Sai tên đăng nhập hoặc mật khẩu"),
    UNAUTHENTICATED(HttpStatus.UNAUTHORIZED, "AUTH_002", "Bạn cần đăng nhập để tiếp tục"),
    INVALID_TOKEN(HttpStatus.UNAUTHORIZED, "AUTH_004", "Phiên đăng nhập không hợp lệ"),
    REFRESH_TOKEN_EXPIRED(HttpStatus.UNAUTHORIZED, "AUTH_004", "Phiên đăng nhập đã hết hạn"),
    ACCOUNT_LOCKED(HttpStatus.FORBIDDEN, "AUTH_010", "Tài khoản đã bị khoá"),
    ACCESS_DENIED(HttpStatus.FORBIDDEN, "AUTH_011", "Bạn không có quyền thực hiện thao tác này"),
    TOO_MANY_LOGIN_ATTEMPTS(HttpStatus.TOO_MANY_REQUESTS, "AUTH_012", "Đăng nhập sai quá nhiều lần, hãy thử lại sau 5 phút"),

    USER_NOT_FOUND(HttpStatus.NOT_FOUND, "USR_001", "Không tìm thấy người dùng"),
    USERNAME_EXISTED(HttpStatus.CONFLICT, "USR_002", "Tên đăng nhập đã tồn tại"),
    EMAIL_EXISTED(HttpStatus.CONFLICT, "USR_003", "Email đã được dùng"),
    CANNOT_MODIFY_SELF(HttpStatus.BAD_REQUEST, "USR_004", "Không thể khoá, xoá hoặc đổi vai trò của chính mình"),
    USER_IN_USE(HttpStatus.CONFLICT, "USR_005", "Người dùng đang được tham chiếu, hãy khoá thay vì xoá"),
    WRONG_CURRENT_PASSWORD(HttpStatus.BAD_REQUEST, "USR_006", "Mật khẩu hiện tại không đúng"),
    SAME_PASSWORD(HttpStatus.BAD_REQUEST, "USR_007", "Mật khẩu mới phải khác mật khẩu hiện tại"),

    CONNECTOR_EXISTED(HttpStatus.CONFLICT, "CON_001", "Tên connector đã tồn tại"),
    CONNECTOR_NOT_FOUND(HttpStatus.NOT_FOUND, "CON_002", "Không tìm thấy connector"),
    CONNECTOR_IN_USE(HttpStatus.CONFLICT, "CON_003", "Connector đang có ứng dụng, hãy xoá hoặc chuyển các ứng dụng trước"),

    APP_EXISTED(HttpStatus.CONFLICT, "APP_001", "Tên ứng dụng đã tồn tại"),
    APP_IN_USE(HttpStatus.CONFLICT, "APP_002", "Ứng dụng còn quyền hoặc nhật ký, hãy tắt thay vì xoá"),
    APP_NOT_FOUND(HttpStatus.NOT_FOUND, "APP_003", "Không tìm thấy ứng dụng"),

    RULE_EXISTED(HttpStatus.CONFLICT, "RULE_101", "Tên rule đã tồn tại"),
    RULE_NOT_FOUND(HttpStatus.NOT_FOUND, "RULE_102", "Không tìm thấy rule"),
    RULE_INVALID_EXPIRY(HttpStatus.BAD_REQUEST, "RULE_103", "Thời điểm hết hạn phải ở trong tương lai"),
    RULE_INVALID_TIME_WINDOW(HttpStatus.BAD_REQUEST, "RULE_104", "Khung giờ phải có cả giờ bắt đầu và giờ kết thúc, và hai giờ phải khác nhau"),
    RULE_INVALID_CIDR(HttpStatus.BAD_REQUEST, "RULE_105", "Dải IP không hợp lệ (ví dụ đúng: 192.168.1.0/24, 10.0.0.5)"),

    SESSION_NOT_FOUND(HttpStatus.NOT_FOUND, "SES_001", "Phiên không tồn tại hoặc đã đóng"),

    VALIDATION_ERROR(HttpStatus.BAD_REQUEST, "VAL_001", "Dữ liệu không hợp lệ"),
    BAD_REQUEST(HttpStatus.BAD_REQUEST, "VAL_002", "Yêu cầu không hợp lệ"),

    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "SYS_001", "Có lỗi xảy ra ở máy chủ"),
    API_NOT_FOUND(HttpStatus.NOT_FOUND, "SYS_002", "Đường dẫn API không tồn tại"),
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "SYS_003", "Phương thức HTTP không được hỗ trợ cho đường dẫn này");

    private final HttpStatus status;
    private final String code;
    private final String message;
}
