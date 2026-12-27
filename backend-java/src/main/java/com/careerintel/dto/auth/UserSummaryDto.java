package com.careerintel.dto.auth;

import com.careerintel.entity.Role;

public record UserSummaryDto(
        Long id,
        String fullName,
        String email,
        Role role,
        boolean aiConsentGranted
) {}
