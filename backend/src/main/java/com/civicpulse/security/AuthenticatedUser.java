package com.civicpulse.security;

import com.civicpulse.model.Role;
import com.civicpulse.model.VerificationStatus;

public record AuthenticatedUser(
        Long userId,
        String email,
        String fullName,
        Role role,
        VerificationStatus verificationStatus
) {
}
