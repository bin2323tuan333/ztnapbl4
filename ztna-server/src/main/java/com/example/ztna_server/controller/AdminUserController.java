package com.example.ztna_server.controller;

import com.example.ztna_server.dto.request.CreateUserRequest;
import com.example.ztna_server.dto.request.UpdatePasswordRequest;
import com.example.ztna_server.dto.request.UpdateUserRequest;
import com.example.ztna_server.dto.response.ApiResponse;
import com.example.ztna_server.dto.response.UserResponse;
import com.example.ztna_server.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/users")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminUserController {

    private final UserService userService;

    // GET  — danh sách user
    @GetMapping
    public ResponseEntity<ApiResponse<List<UserResponse>>> getUsers() {
        return ResponseEntity.ok(
                ApiResponse.<List<UserResponse>>builder()
                        .data(userService.getUsers())
                        .build()
        );
    }

//    @GetMapping
//    public ResponseEntity<ApiResponse<Page<UserResponse>>> getUsers(
//            @RequestParam(defaultValue = "0") int page,
//            @RequestParam(defaultValue = "20") int size) {
//        return ResponseEntity.ok(
//                ApiResponse.<Page<UserResponse>>builder()
//                        .data(userService.getUsersPaged(page, size))
//                        .build()
//        );
//    }

    // GET /{id} — chi tiết 1 user
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<UserResponse>> getUser(@PathVariable UUID id) {
        return ResponseEntity.ok(
                ApiResponse.<UserResponse>builder()
                        .data(userService.getUserByID(id))
                        .build()
        );
    }

    // POST  — tạo user
    @PostMapping
    public ResponseEntity<ApiResponse<UserResponse>> createUser(@Valid @RequestBody CreateUserRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(
                        ApiResponse.<UserResponse>builder()
                                .data(userService.createUser(request))
                                .build()
                );
    }

    // PUT /{id} — sửa họ tên, email, role
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<UserResponse>> updateUser(@PathVariable UUID id,
                                                                @Valid @RequestBody UpdateUserRequest request) {
        return ResponseEntity.ok(
                ApiResponse.<UserResponse>builder()
                        .data(userService.updateUser(id, request))
                        .build()
        );
    }

    // PATCH /{id}/block — khóa tài khoản (thu hồi luôn refresh token)
    @PatchMapping("/{id}/block")
    public ResponseEntity<ApiResponse<Void>> blockUser(@PathVariable UUID id) {
        userService.blockUser(id);
        return ResponseEntity.ok(
                ApiResponse.<Void>builder()
                        .build()
        );
    }

    // PATCH /{id}/unblock — mở khóa tài khoản
    @PatchMapping("/{id}/unblock")
    public ResponseEntity<ApiResponse<Void>> unblockUser(@PathVariable UUID id) {
        userService.unblockUser(id);
        return ResponseEntity.ok(
                ApiResponse.<Void>builder()
                        .build()
        );
    }

    // PUT /{id}/password — admin đặt lại mật khẩu
    @PutMapping("/{id}/password")
    public ResponseEntity<ApiResponse<Void>> resetPassword(@PathVariable UUID id,
                                                           @Valid @RequestBody UpdatePasswordRequest request) {
        userService.resetPassword(id, request);
        return ResponseEntity.ok(
                ApiResponse.<Void>builder()
                        .build()
        );
    }

    // DELETE /{id} — xóa user
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteUser(@PathVariable UUID id) {
        userService.deleteUser(id);
        return ResponseEntity.ok(
                ApiResponse.<Void>builder()
                        .build()
        );
    }
}