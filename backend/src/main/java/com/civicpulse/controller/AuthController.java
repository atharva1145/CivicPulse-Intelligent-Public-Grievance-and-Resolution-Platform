package com.civicpulse.controller;

import com.civicpulse.dto.AuthDtos.*;
import com.civicpulse.model.Role;
import com.civicpulse.security.AuthenticatedUser;
import com.civicpulse.service.AuthService;
import java.util.List;
import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public AuthResponse register(@RequestBody RegisterRequest request) {
        return authService.registerCitizen(request);
    }

    @PostMapping("/login")
    public AuthResponse login(@RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @PostMapping("/verify-identity")
    public AuthResponse verifyIdentity(@RequestBody VerifyIdentityRequest request) {
        return authService.verifyIdentity(request);
    }

    @PostMapping("/request-otp")
    public Map<String, String> requestOtp(@RequestBody Map<String, String> body) {
        String email = body.getOrDefault("email", "");
        String otp = authService.requestOtp(email);
        return Map.of("email", email, "simulatedOtpHint", otp);
    }

    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    public UserSummary me(@AuthenticationPrincipal AuthenticatedUser user) {
        return authService.getUserSummary(user.userId());
    }

    @GetMapping("/staff")
    @PreAuthorize("hasAnyRole('OFFICER','ADMIN')")
    public List<UserSummary> listStaff(@RequestParam(defaultValue = "FIELD_WORKER") Role role) {
        return authService.listStaffByRole(role);
    }
}
