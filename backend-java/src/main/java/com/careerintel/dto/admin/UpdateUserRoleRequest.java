package com.careerintel.dto.admin;

import com.careerintel.entity.Role;
import jakarta.validation.constraints.NotNull;

public record UpdateUserRoleRequest(
        @NotNull(message = "role is required")
        Role role
) {}
