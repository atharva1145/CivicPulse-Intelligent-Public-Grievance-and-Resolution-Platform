package com.civicpulse.service;

import com.civicpulse.dto.AuthDtos.*;
import com.civicpulse.model.Role;
import com.civicpulse.model.UserAccount;
import com.civicpulse.model.VerificationStatus;
import com.civicpulse.repository.UserAccountRepository;
import com.civicpulse.security.JwtService;
import java.security.SecureRandom;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private static final Pattern GOV_ID_PATTERN = Pattern.compile("^[A-Za-z0-9\\-]{6,20}$");
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserAccountRepository userRepo;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(UserAccountRepository userRepo, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.userRepo = userRepo;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public AuthResponse registerCitizen(RegisterRequest request) {
        if (request.email() == null || request.email().isBlank() || request.password() == null || request.password().length() < 6) {
            throw new IllegalArgumentException("Valid email and password (min 6 chars) are required.");
        }
        if (request.fullName() == null || request.fullName().isBlank()) {
            throw new IllegalArgumentException("Full name is required.");
        }
        if (userRepo.existsByEmailIgnoreCase(request.email().trim())) {
            throw new IllegalStateException("An account with this email already exists.");
        }

        UserAccount user = new UserAccount();
        user.setFullName(request.fullName().trim());
        user.setEmail(request.email().trim().toLowerCase());
        user.setPhone(request.phone() == null ? "" : request.phone().trim());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(Role.CITIZEN);
        user.setWardZone(request.wardZone() == null || request.wardZone().isBlank() ? "Ward-01 Shivajinagar-Deccan" : request.wardZone().trim());

        String otp = String.format("%06d", RANDOM.nextInt(1_000_000));
        user.setOtpCode(otp);

        if (request.governmentIdNumber() != null && !request.governmentIdNumber().isBlank()) {
            String normalizedId = request.governmentIdNumber().trim().replaceAll("\\s+", "");
            if (!GOV_ID_PATTERN.matcher(normalizedId).matches()) {
                throw new IllegalArgumentException("Government ID must be 6-20 alphanumeric characters (e.g., 12-digit Aadhaar or Voter ID).");
            }
            user.setGovernmentIdNumber(normalizedId);
            user.setVerificationStatus(VerificationStatus.PENDING_OTP);
        } else {
            user.setVerificationStatus(VerificationStatus.PENDING_OTP);
        }

        UserAccount saved = userRepo.save(user);
        String token = jwtService.generateToken(saved);
        return new AuthResponse(token, toSummary(saved), otp);
    }

    public AuthResponse login(LoginRequest request) {
        if (request.email() == null || request.password() == null) {
            throw new IllegalArgumentException("Email and password are required.");
        }
        UserAccount user = userRepo.findByEmailIgnoreCase(request.email().trim())
                .orElseThrow(() -> new IllegalArgumentException("Invalid email or password."));

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new IllegalArgumentException("Invalid email or password.");
        }

        String token = jwtService.generateToken(user);
        return new AuthResponse(token, toSummary(user), user.getOtpCode());
    }

    @Transactional
    public AuthResponse verifyIdentity(VerifyIdentityRequest request) {
        if (request.email() == null || request.email().isBlank()) {
            throw new IllegalArgumentException("Email is required for verification.");
        }
        UserAccount user = userRepo.findByEmailIgnoreCase(request.email().trim())
                .orElseThrow(() -> new IllegalArgumentException("Account not found."));

        if (request.governmentIdNumber() != null && !request.governmentIdNumber().isBlank()) {
            String normalizedId = request.governmentIdNumber().trim().replaceAll("\\s+", "");
            if (!GOV_ID_PATTERN.matcher(normalizedId).matches()) {
                throw new IllegalArgumentException("Government ID must be 6-20 alphanumeric characters.");
            }
            user.setGovernmentIdNumber(normalizedId);
        }

        if (user.getGovernmentIdNumber() == null || user.getGovernmentIdNumber().isBlank()) {
            throw new IllegalArgumentException("Government ID number is required for identity verification.");
        }

        if (request.otpCode() == null || !request.otpCode().trim().equals(user.getOtpCode())) {
            throw new IllegalArgumentException("Invalid OTP code. Check the simulated OTP hint.");
        }

        user.setVerificationStatus(VerificationStatus.VERIFIED);
        user.setOtpCode(null);
        UserAccount saved = userRepo.save(user);
        return new AuthResponse(jwtService.generateToken(saved), toSummary(saved), null);
    }

    @Transactional
    public String requestOtp(String email) {
        UserAccount user = userRepo.findByEmailIgnoreCase(email.trim())
                .orElseThrow(() -> new IllegalArgumentException("Account not found."));
        String otp = String.format("%06d", RANDOM.nextInt(1_000_000));
        user.setOtpCode(otp);
        if (user.getVerificationStatus() == VerificationStatus.UNVERIFIED) {
            user.setVerificationStatus(VerificationStatus.PENDING_OTP);
        }
        userRepo.save(user);
        return otp;
    }

    public UserSummary getUserSummary(Long userId) {
        UserAccount user = userRepo.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found."));
        return toSummary(user);
    }

    public List<UserSummary> listStaffByRole(Role role) {
        return userRepo.findByRoleOrderByActiveTaskCountAsc(role).stream()
                .map(this::toSummary)
                .toList();
    }

    public UserSummary toSummary(UserAccount user) {
        String maskedId = maskGovId(user.getGovernmentIdNumber());
        String deptCode = user.getDepartment() != null ? user.getDepartment().getCode() : null;
        String deptName = user.getDepartment() != null ? user.getDepartment().getName() : null;
        return new UserSummary(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getPhone(),
                user.getRole(),
                user.getVerificationStatus(),
                maskedId,
                user.getWardZone(),
                deptCode,
                deptName,
                user.getActiveTaskCount()
        );
    }

    private String maskGovId(String govId) {
        if (govId == null || govId.isBlank()) {
            return null;
        }
        if (govId.length() <= 4) {
            return "****";
        }
        return "*".repeat(govId.length() - 4) + govId.substring(govId.length() - 4);
    }
}
