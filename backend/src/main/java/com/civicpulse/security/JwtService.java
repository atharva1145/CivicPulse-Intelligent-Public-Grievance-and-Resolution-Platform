package com.civicpulse.security;

import com.civicpulse.model.Role;
import com.civicpulse.model.UserAccount;
import com.civicpulse.model.VerificationStatus;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@Service
public class JwtService {

    private static final String HEADER_JSON = "{\"alg\":\"HS256\",\"typ\":\"JWT\"}";
    private final byte[] secretBytes;
    private final long expirationMs;
    private final ObjectMapper objectMapper;

    public JwtService(
            @Value("${civicpulse.jwt.secret}") String secret,
            @Value("${civicpulse.jwt.expiration-ms:86400000}") long expirationMs,
            ObjectMapper objectMapper) {
        this.secretBytes = secret.getBytes(StandardCharsets.UTF_8);
        this.expirationMs = expirationMs;
        this.objectMapper = objectMapper;
    }

    public String generateToken(UserAccount user) {
        long nowSec = Instant.now().getEpochSecond();
        long expSec = nowSec + (expirationMs / 1000L);

        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("sub", user.getEmail());
        claims.put("userId", user.getId());
        claims.put("fullName", user.getFullName());
        claims.put("role", user.getRole().name());
        claims.put("verificationStatus", user.getVerificationStatus().name());
        claims.put("iat", nowSec);
        claims.put("exp", expSec);

        String headerPart = base64UrlEncode(HEADER_JSON.getBytes(StandardCharsets.UTF_8));
        String payloadPart = base64UrlEncode(objectMapper.writeValueAsBytes(claims));
        String signingInput = headerPart + "." + payloadPart;
        String signaturePart = base64UrlEncode(hmacSha256(signingInput));
        return signingInput + "." + signaturePart;
    }

    public AuthenticatedUser parseAndValidate(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        String[] parts = token.split("\\.");
        if (parts.length != 3) {
            return null;
        }
        String signingInput = parts[0] + "." + parts[1];
        byte[] expectedSig = hmacSha256(signingInput);
        byte[] actualSig;
        try {
            actualSig = Base64.getUrlDecoder().decode(parts[2]);
        } catch (IllegalArgumentException ex) {
            return null;
        }
        if (!MessageDigest.isEqual(expectedSig, actualSig)) {
            return null;
        }

        byte[] payloadBytes = Base64.getUrlDecoder().decode(parts[1]);
        Map<String, Object> claims = objectMapper.readValue(payloadBytes, new TypeReference<>() {});
        Object expObj = claims.get("exp");
        if (!(expObj instanceof Number expNum) || Instant.now().getEpochSecond() > expNum.longValue()) {
            return null;
        }

        Long userId = claims.get("userId") instanceof Number n ? n.longValue() : null;
        String email = String.valueOf(claims.get("sub"));
        String fullName = String.valueOf(claims.getOrDefault("fullName", email));
        Role role = Role.valueOf(String.valueOf(claims.get("role")));
        VerificationStatus verificationStatus = VerificationStatus.valueOf(
                String.valueOf(claims.getOrDefault("verificationStatus", VerificationStatus.UNVERIFIED.name())));

        return new AuthenticatedUser(userId, email, fullName, role, verificationStatus);
    }

    private byte[] hmacSha256(String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secretBytes, "HmacSHA256"));
            return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to compute HMAC-SHA256 signature", ex);
        }
    }

    private String base64UrlEncode(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
