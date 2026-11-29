package com.dhoon.transfertracker.internal.member.auth;

import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

@Component
public class RefreshTokenProvider {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Pattern FORMAT = Pattern.compile(
            "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.[A-Za-z0-9_-]{43}");

    public String newSessionId() {
        return UUID.randomUUID().toString();
    }

    public String createToken(String sessionId) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return sessionId + "." + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public Optional<ParsedToken> parse(String raw) {
        if (raw == null || raw.length() != 80 || !FORMAT.matcher(raw).matches()) {
            return Optional.empty();
        }
        return Optional.of(new ParsedToken(raw.substring(0, 36), hash(raw)));
    }

    public String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    public boolean matches(String expectedHash, String candidateHash) {
        return MessageDigest.isEqual(expectedHash.getBytes(StandardCharsets.US_ASCII),
                candidateHash.getBytes(StandardCharsets.US_ASCII));
    }

    public record ParsedToken(String sessionId, String hash) {}
}
