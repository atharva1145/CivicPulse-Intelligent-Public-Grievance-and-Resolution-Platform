package com.civicpulse.dto;

import com.civicpulse.model.Role;
import com.civicpulse.model.VerificationStatus;

public record AuthDtos() {

    public record RegisterRequest(
            String fullName,
            String email,
            String phone,
            String password,
            String governmentIdNumber,
            String wardZone
    ) {}

    public record LoginRequest(
            String email,
            String password
    ) {}

    public record VerifyIdentityRequest(
            String email,
            String governmentIdNumber,
            String otpCode
    ) {}

    public record UserSummary(
            Long id,
            String fullName,
            String email,
            String phone,
            Role role,
            VerificationStatus verificationStatus,
            String maskedGovId,
            String wardZone,
            String departmentCode,
            String departmentName,
            int activeTaskCount
    ) {}

    public record AuthResponse(
            String token,
            UserSummary user,
            String simulatedOtpHint
    ) {}
}
