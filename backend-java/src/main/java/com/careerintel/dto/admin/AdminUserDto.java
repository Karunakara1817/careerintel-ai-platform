package com.careerintel.dto.admin;

import com.careerintel.entity.Role;

import java.time.LocalDateTime;

public record AdminUserDto(
        Long id,
        String fullName,
        String email,
        Role role,
        boolean active,
        boolean aiConsentGranted,
        LocalDateTime lastLoginAt,
        LocalDateTime createdAt
) {}
