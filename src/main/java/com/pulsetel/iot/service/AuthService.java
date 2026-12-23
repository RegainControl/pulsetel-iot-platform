package com.pulsetel.iot.service;

import com.pulsetel.iot.config.IotProperties;
import com.pulsetel.iot.domain.dto.LoginRequest;
import com.pulsetel.iot.domain.dto.LoginResponse;
import com.pulsetel.iot.security.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final AuthenticationManager authenticationManager;
    private final JwtTokenProvider tokenProvider;
    private final IotProperties properties;

    @Value("${jwt.expiration-seconds:86400}")
    private long expirationSeconds;

    public LoginResponse login(LoginRequest request) {
        Authentication auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getUsername(), request.getPassword()));
        String role = auth.getAuthorities().stream()
                .map(a -> a.getAuthority().replace("ROLE_", ""))
                .findFirst().orElse("VIEWER");
        String token = tokenProvider.generateToken(auth.getName(), role);
        return new LoginResponse(token, auth.getName(), role, expirationSeconds);
    }
}
