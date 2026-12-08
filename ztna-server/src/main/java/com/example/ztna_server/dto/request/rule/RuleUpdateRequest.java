package com.example.ztna_server.dto.request.rule;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalTime;

/** Sửa thông tin rule: tên, mô tả, thời hạn và điều kiện ngữ cảnh (khung giờ, dải IP). */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RuleUpdateRequest {
    @NotBlank(message = "Tên Rule không được để trống")
    @Size(max = 100, message = "Tên Rule không được vượt quá 100 ký tự")
    private String name;
    @Size(max = 255, message = "Mô tả không được vượt quá 255 ký tự")
    private String description;
    private Instant expiresAt;
    private LocalTime allowedFrom;
    private LocalTime allowedTo;
    @Size(max = 500, message = "Danh sách dải IP không được vượt quá 500 ký tự")
    private String allowedCidrs;
}
