package com.dhoon.transfertracker.internal.member.auth;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class AuthRequestGuard {
    public static final String HEADER = "X-Veyro-Auth";

    private final Set<String> allowedOrigins;

    public AuthRequestGuard(@Value("${app.auth.allowed-origins:${app.oauth.frontend-url:http://localhost:5173}}")
                            String origins) {
        allowedOrigins = Arrays.stream(origins.split(","))
                .map(String::strip).filter(origin -> !origin.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
    }

    public boolean allows(HttpServletRequest request) {
        String origin = request.getHeader("Origin");
        return origin != null && allowedOrigins.contains(origin)
                && "1".equals(request.getHeader(HEADER));
    }
}
