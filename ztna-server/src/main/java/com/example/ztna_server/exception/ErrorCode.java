package com.example.ztna_server.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum ErrorCode {
    //  AUTH
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "AUTH_001", "Invalid username or password"),
    UNAUTHENTICATED(HttpStatus.UNAUTHORIZED, "AUTH_002", "Authentication required"),
    INVALID_TOKEN(HttpStatus.UNAUTHORIZED, "AUTH_004", "Token not valid"),
    REFRESH_TOKEN_EXPIRED(HttpStatus.UNAUTHORIZED, "AUTH_004", "Token has expired"),
    ACCOUNT_LOCKED(HttpStatus.FORBIDDEN, "AUTH_010", "Account is blocked"),
    ACCESS_DENIED(HttpStatus.FORBIDDEN, "AUTH_011", "You do not have permission"),

    //  USER
    USER_NOT_FOUND(HttpStatus.NOT_FOUND, "USR_001", "User not found"),
    USERNAME_EXISTED(HttpStatus.CONFLICT, "USR_002", "Username already exists"),
    EMAIL_EXISTED(HttpStatus.CONFLICT, "USR_003", "Email already exists"),
    CANNOT_MODIFY_SELF(HttpStatus.BAD_REQUEST, "USR_004", "Cannot block, delete or change role of yourself"),
    USER_IN_USE(HttpStatus.CONFLICT, "USR_005", "User is referenced by other data, block it instead of deleting"),
    CURRENT_PASSWORD_INVALID(HttpStatus.BAD_REQUEST, "USR_006", "Current password is incorrect"),
    PASSWORD_CONFIRMATION_MISMATCH(HttpStatus.BAD_REQUEST, "USR_007", "New password confirmation does not match"),
    PASSWORD_UNCHANGED(HttpStatus.BAD_REQUEST, "USR_008", "New password must differ from current password"),

    //  CONNECTOR
    CONNECTOR_EXISTED(HttpStatus.CONFLICT, "CON_001", "Connector name already exists"),
    CONNECTOR_NOT_FOUND(HttpStatus.NOT_FOUND, "CON_002", "Connector not found"),
    CONNECTOR_IN_USE(HttpStatus.CONFLICT, "CON_003", "Connector is in use"),

    //  RESOURCE
    APP_EXISTED(HttpStatus.CONFLICT, "APP_001", "Application name already exists"),
    APP_IN_USE(HttpStatus.CONFLICT, "APP_002", "Application still has permissions or logs, disable it instead of deleting"),

    //  RULE
    RULE_EXISTED(HttpStatus.CONFLICT, "RULE_101", "Rule name already exists"),
    RULE_NOT_FOUND(HttpStatus.NOT_FOUND, "RULE_102", "Rule not found"),
    RULE_INVALID_EXPIRY(HttpStatus.BAD_REQUEST, "RULE_103", "Expiry time must be in the future"),

    //  ROLE
    ROLE_EXISTED(HttpStatus.CONFLICT, "ROLE_001", "Role name already exists"),
    ROLE_IN_USE(HttpStatus.CONFLICT, "ROLE_002", "Role still has members or permissions, remove them first"),
    ROLE_ALREADY_ASSIGNED(HttpStatus.CONFLICT, "ROLE_003", "User already has this role"),
    ROLE_NOT_ASSIGNED(HttpStatus.NOT_FOUND, "ROLE_004", "User does not have this role"),
    PERMISSION_EXISTED(HttpStatus.CONFLICT, "PERM_001", "Permission already granted"),
    PERMISSION_NOT_FOUND(HttpStatus.NOT_FOUND, "PERM_002", "Permission not found"),

    //  VALIDATION
    VALIDATION_ERROR(HttpStatus.BAD_REQUEST, "VAL_001", "Validation failed"),
    BAD_REQUEST(HttpStatus.BAD_REQUEST, "VAL_002", "Invalid request data"),

    //  SYSTEM
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "SYS_001", "Something went wrong"),
    API_NOT_FOUND(HttpStatus.NOT_FOUND, "SYS_002", "Đường dẫn API không tồn tại"),
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "SYS_003", "Phương thức HTTP không được hỗ trợ cho đường dẫn này");

    private final HttpStatus status;
    private final String code;
    private final String message;
}
